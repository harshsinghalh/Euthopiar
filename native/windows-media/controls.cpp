#include <windows.h>
#include <winrt/Windows.Foundation.h>
#include <winrt/Windows.Media.h>
#include <SystemMediaTransportControlsInterop.h>
#include <array>
#include <chrono>
#include <memory>
#include <mutex>
#include <utility>

namespace {
using namespace winrt::Windows::Media;
using namespace std::chrono;
using Controls = SystemMediaTransportControls;
using Status = MediaPlaybackStatus;
using Button = SystemMediaTransportControlsButton;

// This ABI is private to WindowsMedia.kt. WinRT callbacks never enter the JVM.
// Each registration owns a reference to its own mailbox, even during teardown.
enum Request : int { None, Play, Pause, Stop, Next, Previous, Forward, Back, Seek, Rate, Overflow };
struct Message { Request type; double value; };
struct Mailbox {
    winrt::slim_mutex lock;
    std::array<Message, 32> queue{};
    size_t start = 0;
    size_t count = 0;
    unsigned int lost = 0;

    void push(Request type, double value = 0) noexcept {
        std::lock_guard guard(lock);
        if (count == queue.size()) {
            ++lost;
            return;
        }
        queue[(start + count) % queue.size()] = {type, value};
        ++count;
    }

    Message poll() noexcept {
        std::lock_guard guard(lock);
        if (lost) return {Overflow, static_cast<double>(std::exchange(lost, 0u))};
        if (!count) return {None, 0};
        const auto message = queue[start];
        start = (start + 1) % queue.size();
        --count;
        return message;
    }
};

template<typename F>
HRESULT checked(F&& action) noexcept {
    try {
        action();
        return S_OK;
    } catch (...) {
        return winrt::to_hresult();
    }
}

struct Session {
    Controls controls{nullptr};
    std::shared_ptr<Mailbox> messages = std::make_shared<Mailbox>();
    winrt::event_token button{}, position{}, rate{};

    void bind(HWND root, const wchar_t* title, int adjacent) {
        auto factory = winrt::get_activation_factory<Controls, ISystemMediaTransportControlsInterop>();
        winrt::check_hresult(factory->GetForWindow(root, winrt::guid_of<Controls>(), winrt::put_abi(controls)));
        controls.IsEnabled(false);
        controls.IsPlayEnabled(true);
        controls.IsPauseEnabled(true);
        controls.IsStopEnabled(true);
        controls.IsPreviousEnabled((adjacent & 1) != 0);
        controls.IsNextEnabled((adjacent & 2) != 0);
        controls.IsFastForwardEnabled(false);
        controls.IsRewindEnabled(false);
        controls.PlaybackStatus(Status::Changing);
        auto display = controls.DisplayUpdater();
        display.ClearAll();
        display.Type(MediaPlaybackType::Video);
        display.VideoProperties().Title(title);
        display.Update();

        button = controls.ButtonPressed([q = messages](auto const&, auto const& event) {
            switch (event.Button()) {
                case Button::Play: q->push(Play); break;
                case Button::Pause: q->push(Pause); break;
                case Button::Stop: q->push(Stop); break;
                case Button::Next: q->push(Next); break;
                case Button::Previous: q->push(Previous); break;
                case Button::FastForward: q->push(Forward); break;
                case Button::Rewind: q->push(Back); break;
                default: break;
            }
        });
        position = controls.PlaybackPositionChangeRequested([q = messages](auto const&, auto const& event) {
            q->push(Seek, duration<double, std::milli>(event.RequestedPlaybackPosition()).count());
        });
        rate = controls.PlaybackRateChangeRequested([q = messages](auto const&, auto const& event) {
            q->push(Rate, event.RequestedPlaybackRate());
        });
        controls.IsEnabled(true);
    }

    HRESULT shutdown() noexcept {
        if (!controls) return S_OK;
        if (button.value) controls.ButtonPressed(button);
        if (position.value) controls.PlaybackPositionChangeRequested(position);
        if (rate.value) controls.PlaybackRateChangeRequested(rate);
        // Continue cleanup after a disconnected session. Report the first error.
        HRESULT result = S_OK;
        auto attempt = [&result](auto action) {
            const HRESULT hr = checked(action);
            if (FAILED(hr) && SUCCEEDED(result)) result = hr;
        };
        attempt([&] { controls.PlaybackStatus(Status::Closed); });
        attempt([&] { controls.IsEnabled(false); });
        attempt([&] {
            auto display = controls.DisplayUpdater();
            display.ClearAll();
            display.Update();
        });
        return result;
    }
};
}

#define API extern "C" __declspec(dllexport)
API int eut_version() noexcept { return 1; }

API HRESULT eut_open(HWND canvas, const wchar_t* title, int adjacent, Session** output) noexcept {
    const auto root = GetAncestor(canvas, GA_ROOT);
    DWORD owner = 0;
    if (!root || !GetWindowThreadProcessId(root, &owner) || owner != GetCurrentProcessId() ||
        !title || !output) return E_INVALIDARG;
    const HRESULT initialized = checked([] { winrt::init_apartment(winrt::apartment_type::multi_threaded); });
    if (FAILED(initialized)) return initialized;
    std::unique_ptr<Session> session;
    const HRESULT result = checked([&] {
        session = std::make_unique<Session>();
        session->bind(root, title, adjacent);
    });
    if (SUCCEEDED(result)) {
        *output = session.release();
    } else {
        if (session) session->shutdown();
        session.reset();
        winrt::uninit_apartment();
    }
    return result;
}

API HRESULT eut_update(Session* session, int status, int seekable, int64_t positionMs,
                       int64_t durationMs, double speed) noexcept {
    if (!session || status < 0 || status > 3 || positionMs < 0 || positionMs > durationMs ||
        durationMs > INT64_MAX / 10000 || !(speed >= 0.25 && speed <= 4.0)) return E_INVALIDARG;
    return checked([&] {
        auto& controls = session->controls;
        const Status states[] = {Status::Changing, Status::Playing, Status::Paused, Status::Stopped};
        const auto target = states[status];
        if (controls.PlaybackStatus() != target) controls.PlaybackStatus(target);
        if (controls.PlaybackRate() != speed) controls.PlaybackRate(speed);
        const bool canSeek = seekable != 0;
        if (controls.IsFastForwardEnabled() != canSeek) controls.IsFastForwardEnabled(canSeek);
        if (controls.IsRewindEnabled() != canSeek) controls.IsRewindEnabled(canSeek);
        SystemMediaTransportControlsTimelineProperties timeline;
        timeline.StartTime(milliseconds(0));
        timeline.MinSeekTime(milliseconds(0));
        timeline.EndTime(milliseconds(durationMs));
        timeline.MaxSeekTime(milliseconds(canSeek ? durationMs : 0));
        timeline.Position(milliseconds(positionMs));
        controls.UpdateTimelineProperties(timeline);
    });
}

API int eut_poll(Session* session, double* value) noexcept {
    const auto message = session->messages->poll();
    *value = message.value;
    return message.type;
}

API HRESULT eut_close(Session* session) noexcept {
    const auto result = session->shutdown();
    delete session;
    winrt::uninit_apartment();
    return result;
}
