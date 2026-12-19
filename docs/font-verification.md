# Checking offline desktop fonts with Skia

Euthopiar does not host, provide, or distribute media content; all metadata and streams come from third-party plugins and addons configured by the user.

On the Debian 13 x64 test host, all seven samples resolved for each of the regular, semibold and bold packaged fonts. JetBrains Sans supplied the Latin glyphs. The system supplied Noto Sans CJK JP and KR, Noto Sans Arabic, Noto Sans Devanagari and Noto Color Emoji. The Chinese and Japanese samples both resolved to the Japanese CJK family. Regional glyph variants still need visual review.

The first check asked the fallback API for every glyph and failed at Latin U+0045. Skia can return null when there is no fallback for a character. The corrected check opens the actual bundled font first. It asks the fallback API only when the primary font lacks the code point and verifies a nonzero glyph ID before reporting success. This is a coverage test. It cannot establish subtitle layout, ligature shaping, right-to-left ordering or visual parity.

## Run the check

In a temporary directory save the following probe as `FontCheck.java`. The Skiko version used here exposes the two Kotlin inline class methods with generated JVM names.

```java
import org.jetbrains.skia.*;
import java.util.*;
class FontCheck {
    public static void main(String[] args) throws Exception {
        FontMgr mgr = FontMgr.Companion.getDefault(); Typeface base = Objects.requireNonNull(mgr.makeFromFile(args[0],0));
        var m = Arrays.stream(FontMgr.class.getMethods()).filter(f -> f.getName().startsWith("matchFamilyStyleCharacter-")).findFirst().orElseThrow();
        var style = Arrays.stream(FontStyle.Companion.getClass().getMethods()).filter(f -> f.getName().startsWith("getNORMAL-")).findFirst().orElseThrow().invoke(FontStyle.Companion);
        for (String sample : List.of("en:Euthopiar", "zh:电影", "ja:映画", "ko:영화", "ar:أفلام", "hi:फ़िल्म", "und:😀🎬")) {
            String[] pair=sample.split(":");
            var families = new TreeSet<String>();
            for (int cp:pair[1].codePoints().toArray()) {
                if (base.getUTF32Glyph(cp)!=0) { families.add(base.getFamilyName()); continue; }
                try (Typeface typeface=(Typeface)m.invoke(mgr,base.getFamilyName(),style,new String[]{pair[0]},cp)) {
                    if(typeface==null||typeface.getUTF32Glyph(cp)==0) throw new AssertionError("Missing glyph "+cp);
                    families.add(typeface.getFamilyName());
                }
            }
            System.out.println("PASS "+sample+" "+families);
        }
    }
}
```

Set `APP` to the absolute path ending in `squashfs-root/opt/Euthopiar/lib/app` from the extracted AppImage and `JDK` to the JBR SDK 25 directory. Run on the same architecture as the package.

```bash
set -e
for weight in regular semibold bold; do
  unzip -p "$APP"/EuthopiarDesktop-*.jar "jetbrains_sans_$weight.ttf" > "sans_$weight.ttf"
  "$JDK/bin/java" -Djava.awt.headless=true --enable-native-access=ALL-UNNAMED \
    -Dskiko.library.path="$APP" -cp "$APP/*" FontCheck.java "$PWD/sans_$weight.ttf"
done
```

## Packaged application check

On a Debian 13 x64 host with the font families above, the Linux app image prepared for 267cbf7 rendered `Amélie 星の旅 أهلاً नमस्ते 🚀` on Home and Details without visible missing glyphs. The Details description also displayed `A film · 电影 · أهلاً وسهلاً · सिनेमा · 🎬 • 2026`. The loopback addon used a locally generated FFmpeg test pattern. Both screens were inspected in a 1240 by 820 window under Xvfb. The samples cover the Compose text path only. Subtitle font selection is handled by the media runtime and Windows still needs a separate visual check.

## Linux subtitle fallback regression

A loopback Stremio addon returned a direct synthetic MP4 with a subtitle URL and request header. Each test used the same visible cue `Amélie 星の旅 أهلاً नमस्ते 🚀` in one format. FFmpeg converted the SRT input to ASS and WebVTT for the other runs. In the 267cbf7 Linux package the last character rendered as a box in all three formats. A native trace with `mpv --no-config --vo=x11 --sub-file=test.srt --msg-level=ass=trace,sub=trace test.mp4` reported no usable fallback for glyph 0x1F680. Adding only a font directory still let Fontconfig prefer a color font.

The worker-specific configuration loads the distribution's font rules, includes the bundled Noto Emoji outline font, and excludes the incompatible Noto Color Emoji family for libass. The Compose UI retains the host's color font. A custom FONTCONFIG_FILE or FONTCONFIG_PATH takes precedence. After the fix, the native trace selected NotoEmoji-Regular. Screens captured during each packaged playback showed the outline rocket alongside the other scripts in all three formats.

Run `python3 tests/stress/subtitle_fonts.py packaging/linux/subtitle-fonts` from the repository root with Fontconfig and an FFmpeg build supporting libass. The Linux packaging step runs this against its staged directory as well. It checks the font and license hashes, asks Fontconfig for the installed glyph, renders two frames of each format and rejects blank frames or a failed glyph fallback. This is a native rendering check. It does not establish complete script coverage or Windows subtitle behavior.
