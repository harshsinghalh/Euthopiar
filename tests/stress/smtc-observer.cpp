// A separate process exercises the public Windows media controller API. Only
// act on the exact ephemeral test title, never on the user's current session.
#include <windows.h>
#include <winrt/Windows.Foundation.h>
#include <winrt/Windows.Foundation.Collections.h>
#include <winrt/Windows.Media.Control.h>
#include <chrono>
#include <cstdio>
#include <string_view>
#include <thread>

using namespace std::chrono_literals;
using namespace winrt::Windows::Media::Control;
using State = GlobalSystemMediaTransportControlsSessionPlaybackStatus;
using Manager = GlobalSystemMediaTransportControlsSessionManager;

int wmain(int argc, wchar_t** argv) {
    if (argc != 2 || !std::wstring_view(argv[1]).starts_with(L"Euthopiar-SMTC-")) return 2;
    try {
        winrt::init_apartment();
        auto manager = Manager::RequestAsync().get();
        for (int retry = 0; retry < 60; ++retry) {
            for (auto const& session : manager.GetSessions()) {
                auto properties = session.TryGetMediaPropertiesAsync().get();
                if (!properties || properties.Title() != argv[1]) continue;
                if (session.GetPlaybackInfo().PlaybackStatus() != State::Playing ||
                    session.GetTimelineProperties().EndTime() != 120s) continue;
                if (!session.TryPauseAsync().get()) return 3;
                for (int wait = 0; wait < 50; ++wait) {
                    if (session.GetPlaybackInfo().PlaybackStatus() == State::Paused) {
                        if (!session.TryChangePlaybackPositionAsync(37LL * 10000000).get()) return 4;
                        for (int seek = 0; seek < 50; ++seek) {
                            if (session.GetTimelineProperties().Position() == 37s) {
                                if (!session.TryPlayAsync().get()) return 5;
                                return 0;
                            }
                            std::this_thread::sleep_for(100ms);
                        }
                        return 6;
                    }
                    std::this_thread::sleep_for(100ms);
                }
                return 7;
            }
            std::this_thread::sleep_for(100ms);
        }
        std::fputs("SMTC test session, status or duration not visible\n", stderr);
        return 8;
    } catch (winrt::hresult_error const& failure) {
        std::fprintf(stderr, "GSMTC HRESULT 0x%08x\n", static_cast<unsigned>(failure.code().value));
        return 9;
    }
}
