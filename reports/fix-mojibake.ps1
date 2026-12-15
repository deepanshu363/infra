$ErrorActionPreference = 'Stop'
$p = "C:\Users\DeepanshuAggarwal\jarvis\reports\deepanshu-network-devops-primer.html"

# Read as UTF-8
$text = [System.IO.File]::ReadAllText($p, [System.Text.Encoding]::UTF8)
$before = $text.Length

# Correct mojibake table.
# Original byte -> Windows-1252 name -> chars we see in file after being re-encoded as UTF-8
#   Byte 0x80 -> U+20AC  (€)
#   Byte 0x91 -> U+2018  (')  left single
#   Byte 0x92 -> U+2019  (')  right single
#   Byte 0x93 -> U+201C  (")  left double
#   Byte 0x94 -> U+201D  (")  right double
#   Byte 0x95 -> U+2022  (•)  bullet
#   Byte 0x96 -> U+2013  (-)  en-dash
#   Byte 0x97 -> U+2014  (-)  em-dash
#
# Every UTF-8 3-byte char starting with 0xE2 becomes "â€X" in mojibake where X depends
# on the third byte's Windows-1252 mapping.
#
# For each real character we want to restore:
#   Real char  UTF-8 bytes   Mojibake chars (byte1 -> U+00E2, byte2 -> Win1252(80), byte3 -> Win1252(third))
#   —  U+2014  E2 80 94  ->  â € "  (U+00E2 U+20AC U+201D)
#   -  U+2013  E2 80 93  ->  â € "  (U+00E2 U+20AC U+201C)
#   '  U+2018  E2 80 98  ->  â € ˜  (U+00E2 U+20AC U+02DC)
#   '  U+2019  E2 80 99  ->  â € ™  (U+00E2 U+20AC U+2122)
#   "  U+201C  E2 80 9C  ->  â € œ  (U+00E2 U+20AC U+0153)
#   "  U+201D  E2 80 9D  ->  â €    (U+00E2 U+20AC U+009D)
#   •  U+2022  E2 80 A2  ->  â € ¢  (U+00E2 U+20AC U+00A2)
#   …  U+2026  E2 80 A6  ->  â € ¦  (U+00E2 U+20AC U+00A6)
#
#   ->  U+2192  E2 86 92  ->  â † '  (U+00E2 U+2020 U+2019)
#   <-  U+2190  E2 86 90  ->  â †    (U+00E2 U+2020 U+0090)
#   ↑  U+2191  E2 86 91  ->  â † '  (U+00E2 U+2020 U+2018)
#   ↓  U+2193  E2 86 93  ->  â † "  (U+00E2 U+2020 U+201C)
#
#   Box drawings E2 94 XX for many XX
#   │  U+2502  E2 94 82  ->  â " ‚  (U+00E2 U+201D U+201A)
#   ─  U+2500  E2 94 80  ->  â " €  (U+00E2 U+201D U+20AC)
#   ┬  U+252C  E2 94 AC  ->  â " ¬  (U+00E2 U+201D U+00AC)
#   └  U+2514  E2 94 94  ->  â " "  (U+00E2 U+201D U+201D)
#   ┐  U+2510  E2 94 90  ->  â "    (U+00E2 U+201D U+0090)
#   ┘  U+2518  E2 94 98  ->  â " ˜  (U+00E2 U+201D U+02DC)
#   ┌  U+250C  E2 94 8C  ->  â " Œ  (U+00E2 U+201D U+0152)
#   ┼  U+253C  E2 94 BC  ->  â " ¼  (U+00E2 U+201D U+00BC)
#   ├  U+251C  E2 94 9C  ->  â " œ  (U+00E2 U+201D U+0153)
#   ┤  U+2524  E2 94 A4  ->  â " ¤  (U+00E2 U+201D U+00A4)
#   ▶  U+25B6  E2 96 B6  ->  â - ¶  (U+00E2 U+2013 U+00B6)
#   ▸  U+25B8  E2 96 B8  ->  â - ¸  (U+00E2 U+2013 U+00B8)
#   ★  U+2605  E2 98 85  ->  â ˜ …  (U+00E2 U+02DC U+2026)
#   ♦  U+2666  E2 99 A6  ->  â ™ ¦  (U+00E2 U+2122 U+00A6)
#   ⚠  U+26A0  E2 9A A0  ->  â š    (U+00E2 U+0161 U+00A0)

$fixes = @(
    # Punctuation
    @{ From = [char]0x00E2 + [char]0x20AC + [char]0x201D ; To = [char]0x2014 } # em-dash —
    @{ From = [char]0x00E2 + [char]0x20AC + [char]0x201C ; To = [char]0x2013 } # en-dash –
    @{ From = [char]0x00E2 + [char]0x20AC + [char]0x02DC ; To = [char]0x2018 } # left single '
    @{ From = [char]0x00E2 + [char]0x20AC + [char]0x2122 ; To = [char]0x2019 } # right single '
    @{ From = [char]0x00E2 + [char]0x20AC + [char]0x0153 ; To = [char]0x201C } # left double "
    @{ From = [char]0x00E2 + [char]0x20AC + [char]0x009D ; To = [char]0x201D } # right double "
    @{ From = [char]0x00E2 + [char]0x20AC + [char]0x00A2 ; To = [char]0x2022 } # bullet •
    @{ From = [char]0x00E2 + [char]0x20AC + [char]0x00A6 ; To = [char]0x2026 } # ellipsis …

    # Arrows
    @{ From = [char]0x00E2 + [char]0x2020 + [char]0x2019 ; To = [char]0x2192 } # right arrow ->
    @{ From = [char]0x00E2 + [char]0x2020 + [char]0x0090 ; To = [char]0x2190 } # left arrow <-
    @{ From = [char]0x00E2 + [char]0x2020 + [char]0x2018 ; To = [char]0x2191 } # up arrow
    @{ From = [char]0x00E2 + [char]0x2020 + [char]0x201C ; To = [char]0x2193 } # down arrow

    # Box drawing (E2 94 XX)
    @{ From = [char]0x00E2 + [char]0x201D + [char]0x201A ; To = [char]0x2502 } # │
    @{ From = [char]0x00E2 + [char]0x201D + [char]0x20AC ; To = [char]0x2500 } # -
    @{ From = [char]0x00E2 + [char]0x201D + [char]0x00AC ; To = [char]0x252C } # ┬
    @{ From = [char]0x00E2 + [char]0x201D + [char]0x201D ; To = [char]0x2514 } # └
    @{ From = [char]0x00E2 + [char]0x201D + [char]0x0090 ; To = [char]0x2510 } # ┐
    @{ From = [char]0x00E2 + [char]0x201D + [char]0x02DC ; To = [char]0x2518 } # ┘
    @{ From = [char]0x00E2 + [char]0x201D + [char]0x0152 ; To = [char]0x250C } # ┌
    @{ From = [char]0x00E2 + [char]0x201D + [char]0x00BC ; To = [char]0x253C } # ┼
    @{ From = [char]0x00E2 + [char]0x201D + [char]0x0153 ; To = [char]0x251C } # ├
    @{ From = [char]0x00E2 + [char]0x201D + [char]0x00A4 ; To = [char]0x2524 } # ┤

    # Bullets & marks used in style boxes
    @{ From = [char]0x00E2 + [char]0x2013 + [char]0x00B6 ; To = [char]0x25B6 } # ▶
    @{ From = [char]0x00E2 + [char]0x2013 + [char]0x00B8 ; To = [char]0x25B8 } # ▸
    @{ From = [char]0x00E2 + [char]0x02DC + [char]0x2026 ; To = [char]0x2605 } # ★
    @{ From = [char]0x00E2 + [char]0x2122 + [char]0x00A6 ; To = [char]0x2666 } # ♦
    @{ From = [char]0x00E2 + [char]0x0161 + [char]0x00A0 ; To = [char]0x26A0 } # ⚠

    # Common Latin-1 (Ã prefix)
    @{ From = [char]0x00C3 + [char]0x00A9 ; To = [char]0x00E9 } # é
    @{ From = [char]0x00C3 + [char]0x00A8 ; To = [char]0x00E8 } # è
    @{ From = [char]0x00C3 + [char]0x00AA ; To = [char]0x00EA } # ê
    @{ From = [char]0x00C3 + [char]0x00AB ; To = [char]0x00EB } # ë
    @{ From = [char]0x00C3 + [char]0x00B1 ; To = [char]0x00F1 } # ñ
    @{ From = [char]0x00C3 + [char]0x00A7 ; To = [char]0x00E7 } # ç
    @{ From = [char]0x00C3 + [char]0x00BC ; To = [char]0x00FC } # ü
    @{ From = [char]0x00C3 + [char]0x00A4 ; To = [char]0x00E4 } # ä
    @{ From = [char]0x00C3 + [char]0x00B6 ; To = [char]0x00F6 } # ö
    @{ From = [char]0x00C3 + [char]0x009F ; To = [char]0x00DF } # ß

    # Extra shapes & math (found in diagrams)
    @{ From = [char]0x00E2 + [char]0x2013 + [char]0x00BC ; To = [char]0x25BC } # ▼ down triangle
    @{ From = [char]0x00E2 + [char]0x2013 + [char]0x00BA ; To = [char]0x25BA } # ► right triangle
    @{ From = [char]0x00E2 + [char]0x2014 + [char]0x201E ; To = [char]0x25C4 } # ◄ left triangle
    @{ From = [char]0x00E2 + [char]0x2014 + [char]0x008F ; To = [char]0x25CF } # ● black circle
    @{ From = [char]0x00E2 + [char]0x2022 + [char]0x0090 ; To = [char]0x2550 } # ═ double horizontal box
    @{ From = [char]0x00E2 + [char]0x2030 + [char]0x02C6 ; To = [char]0x2248 } # ≈
    @{ From = [char]0x00E2 + [char]0x2030 + [char]0x00A4 ; To = [char]0x2264 } # ≤
    @{ From = [char]0x00E2 + [char]0x2030 + [char]0x00A5 ; To = [char]0x2265 } # ≥
    @{ From = [char]0x00E2 + [char]0x02C6 + [char]0x017E ; To = [char]0x221E } # ∞
    @{ From = [char]0x00E2 + [char]0x2021 + [char]0x2019 ; To = [char]0x21D2 } # ⇒
    @{ From = [char]0x00E2 + [char]0x0153 + [char]0x201C ; To = [char]0x2713 } # ✓

    # Non-breaking sequences (Â prefix)
    @{ From = [char]0x00C2 + [char]0x00A0 ; To = [char]0x00A0 } # nbsp
    @{ From = [char]0x00C2 + [char]0x00B0 ; To = [char]0x00B0 } # °
    @{ From = [char]0x00C2 + [char]0x00A9 ; To = [char]0x00A9 } # ©
    @{ From = [char]0x00C2 + [char]0x00AE ; To = [char]0x00AE } # ®
    @{ From = [char]0x00C2 + [char]0x00A3 ; To = [char]0x00A3 } # £
    @{ From = [char]0x00C2 + [char]0x00A5 ; To = [char]0x00A5 } # ¥
    @{ From = [char]0x00C2 + [char]0x00BF ; To = [char]0x00BF } # ¿
    @{ From = [char]0x00C2 + [char]0x00A2 ; To = [char]0x00A2 } # ¢
    @{ From = [char]0x00C2 + [char]0x00A7 ; To = [char]0x00A7 } # §
    @{ From = [char]0x00C2 + [char]0x00B1 ; To = [char]0x00B1 } # ±
    @{ From = [char]0x00C2 + [char]0x00B2 ; To = [char]0x00B2 } # ²
    @{ From = [char]0x00C2 + [char]0x00B3 ; To = [char]0x00B3 } # ³
    @{ From = [char]0x00C2 + [char]0x00B7 ; To = [char]0x00B7 } # ·
    @{ From = [char]0x00C2 + [char]0x00BB ; To = [char]0x00BB } # »
    @{ From = [char]0x00C2 + [char]0x00AB ; To = [char]0x00AB } # «
)

$totalReplaced = 0
foreach ($f in $fixes) {
    $countBefore = $text.Length
    $text = $text.Replace($f.From, $f.To)
    $countAfter = $text.Length
    $delta = ($countBefore - $countAfter) / [Math]::Max(1, ($f.From.Length - $f.To.Length))
    if ($delta -gt 0) {
        "  replaced {0,4} occurrences of mojibake -> U+{1:X4} ({2})" -f $delta, [int]$f.To, $f.To
        $totalReplaced += $delta
    }
}

# Write back as UTF-8 WITHOUT BOM (safer)
$utf8NoBom = New-Object System.Text.UTF8Encoding($false)
[System.IO.File]::WriteAllText($p, $text, $utf8NoBom)

$afterBytes = (Get-Item $p).Length
"---"
"before: $before chars   after: $($text.Length) chars   file: $afterBytes bytes"
"total replacements: $totalReplaced"
"BOM removed (file is now UTF-8 without BOM)"

# Final leftover check
$leftoverA = ($text.ToCharArray() | Where-Object { $_ -eq [char]0x00E2 }).Count
$leftoverB = ($text.ToCharArray() | Where-Object { $_ -eq [char]0x20AC }).Count
"leftover stray 'â' (U+00E2): $leftoverA"
"leftover stray '€' (U+20AC): $leftoverB"