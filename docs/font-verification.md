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
