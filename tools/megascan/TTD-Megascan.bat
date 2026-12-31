<# : TTD Megascan. Double-click this file. It makes terrain with the mod's AI models and counts where each megastructure fits.
@echo off
setlocal
title TTD Megascan
set "TTD_SELF=%~f0"
set "TTD_PS1=%TEMP%\ttd-megascan-%RANDOM%%RANDOM%.ps1"
copy /y "%~f0" "%TTD_PS1%" >nul || (echo Could not write to the temp folder. & pause & exit /b 1)
powershell -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%TTD_PS1%"
set "TTD_CODE=%ERRORLEVEL%"
del "%TTD_PS1%" >nul 2>nul
if not defined TTD_NOPAUSE pause
exit /b %TTD_CODE%
#>
# Made by tools/megascan/build.py from the template and the Java files beside it. Windows PowerShell 5.1 or newer.
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12
Add-Type -AssemblyName System.IO.Compression.FileSystem
$OnWindows = [IO.Path]::DirectorySeparatorChar -eq '\'
$Sep = [IO.Path]::PathSeparator
$Repo = 'RyanMichalak9808/terrain-diffusion-mc'
$Build = if ($env:TTD_SCAN_BUILD) { $env:TTD_SCAN_BUILD } else { 'cuda' }
$Curl = if ($OnWindows) { 'curl.exe' } else { 'curl' }
$Headers = @{ 'User-Agent' = 'ttd-megascan' }
$BaseModelBytes = 2029994361

function Say($text, $color = 'Gray') { Write-Host $text -ForegroundColor $color }
function Step($text) { Write-Host ''; Write-Host "== $text" -ForegroundColor Cyan }
function Fail($text) { throw "STOP:$text" }
function Ask($question, $default = '') {
    $answer = Read-Host $(if ("$default" -ne '') { "$question [$default]" } else { $question })
    if ($null -eq $answer) { Fail 'No answer was given.' }
    if ($answer.Trim() -eq '') { return "$default" }
    return $answer.Trim()
}
function AskInt($question, $default, $min, $max) {
    while ($true) {
        $n = 0
        if ([int]::TryParse((Ask $question $default), [ref]$n) -and $n -ge $min -and $n -le $max) { return $n }
        Say "Please type a whole number from $min to $max."
    }
}
function MakeDir($path) { [void][IO.Directory]::CreateDirectory($path) }
function Exists($path) { return [bool]($path -and (Test-Path -LiteralPath $path)) }
function Sha256($path) { return (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash.ToLower() }
function Download($url, $target) {
    & $Curl -L --fail --retry 4 --retry-delay 3 --progress-bar -o $target $url
    if ($LASTEXITCODE -ne 0) { Fail "The download failed: $url`nCheck your internet connection and run this again." }
}
function GetJson($url) { return Invoke-RestMethod -Uri $url -Headers $Headers -UseBasicParsing -TimeoutSec 60 }
function Escaped($path) { return (($path -split '/' | ForEach-Object { [Uri]::EscapeDataString($_) }) -join '/') }
function RepoFiles($path) { return @(GetJson "https://api.github.com/repos/$Repo/contents/$(Escaped $path)" | ForEach-Object { $_ }) }
function RawUrl($path) { return "https://raw.githubusercontent.com/$Repo/HEAD/$(Escaped $path)" }

function FindJava {
    foreach ($j in @($env:TTD_SCAN_JAVA, (Join-Path $Root 'java\bin\java.exe'), $(if ($Pregen) { Join-Path $Pregen 'java\bin\java.exe' }))) { if (Exists $j) { return $j } }
    Step 'Java 25 (kept inside this folder, nothing is installed on Windows)'
    $asset = @(GetJson 'https://api.adoptium.net/v3/assets/latest/25/hotspot?os=windows&architecture=x64&image_type=jre' | ForEach-Object { $_ })[0].binary.package
    $zip = Join-Path $Root 'java.zip'
    Download $asset.link $zip
    if ((Sha256 $zip) -ne $asset.checksum) { Remove-Item -LiteralPath $zip; Fail 'The Java download was damaged. Run this again.' }
    $tmp = Join-Path $Root 'java-tmp'
    if (Exists $tmp) { Remove-Item -LiteralPath $tmp -Recurse -Force }
    [IO.Compression.ZipFile]::ExtractToDirectory($zip, $tmp)
    Move-Item -LiteralPath @(Get-ChildItem -LiteralPath $tmp -Directory)[0].FullName -Destination (Join-Path $Root 'java')
    Remove-Item -LiteralPath $tmp -Recurse -Force
    Remove-Item -LiteralPath $zip -Force
    return (Join-Path $Root 'java\bin\java.exe')
}
function DownloadMod($release, $name, $sha) {
    Step "Terrain Diffusion $name"
    $parts = @(RepoFiles "$release/$Build" | Where-Object { $_.name -match '\.part\d+$' } | Sort-Object { [int]($_.name -replace '^.*\.part', '') })
    if ($parts.Count -eq 0) { Fail 'The parts of the Terrain Diffusion jar were not found.' }
    $joined = Join-Path $Lib "$name.new"
    $out = [IO.File]::Create($joined)
    try {
        foreach ($p in $parts) {
            $file = Join-Path $Lib $p.name
            if (-not ((Exists $file) -and (Get-Item -LiteralPath $file).Length -eq $p.size)) { Download (RawUrl $p.path) $file }
            $in = [IO.File]::OpenRead($file)
            try { $in.CopyTo($out) } finally { $in.Dispose() }
        }
    } finally { $out.Dispose() }
    $good = (Sha256 $joined) -eq $sha
    foreach ($p in $parts) { Remove-Item -LiteralPath (Join-Path $Lib $p.name) -Force }
    if (-not $good) { Remove-Item -LiteralPath $joined; Fail 'The Terrain Diffusion download was damaged. Run this again.' }
    Move-Item -LiteralPath $joined -Destination (Join-Path $Lib $name) -Force
    return (Join-Path $Lib $name)
}
function FindMod {
    # The newest release; a jar that is already on this PC is used when it is exactly that file.
    try {
        $dir = @(RepoFiles 'releases' | Where-Object { $_.type -eq 'dir' -and $_.name -match '^\d+(\.\d+)+$' } | Sort-Object { [version]$_.name } -Descending)[0]
        $release = @(RepoFiles $dir.path | Where-Object { $_.type -eq 'dir' })[0].path
        $sums = @(RepoFiles $release | Where-Object { $_.name -like 'SHA256SUMS*' })[0]
        $line = @((Invoke-RestMethod -Uri (RawUrl $sums.path) -Headers $Headers -UseBasicParsing) -split "`n" | Where-Object { $_ -match "-$Build\+" })[0]
    } catch {
        $old = @(Get-ChildItem -LiteralPath $Lib -Filter "terrain-diffusion-mc-*-$Build+*.jar" -File | Sort-Object LastWriteTime -Descending)
        if ($old.Count -gt 0) { Say "GitHub could not be reached, so this uses $($old[0].Name)."; return $old[0].FullName }
        Fail "GitHub could not be reached: $_"
    }
    $sha, $name = $line.Trim() -split '\s+', 2
    foreach ($folder in $Lib, $(if ($Pregen) { Join-Path $Pregen 'server\mods' }), $(if ($Game) { Join-Path $Game 'mods' })) {
        if (-not $folder) { continue }
        $jar = Join-Path $folder $name
        if ((Exists $jar) -and (Sha256 $jar) -eq $sha) { return $jar }
    }
    return DownloadMod $release $name $sha
}
function Unpack($jar) {
    # The AI library, and the mod's few files for one game version, sit inside the mod's jar.
    $to = Join-Path $Lib ('unpacked-' + (Sha256 $jar).Substring(0, 12))
    $zip = [IO.Compression.ZipFile]::OpenRead($jar)
    try {
        foreach ($e in $zip.Entries) {
            if ($e.FullName -notmatch '^META-INF/(jars/.+|versions/.+-mc26_3)\.jar$') { continue }
            $file = Join-Path $to $e.Name
            if (-not ((Exists $file) -and (Get-Item -LiteralPath $file).Length -eq $e.Length)) {
                MakeDir $to
                [IO.Compression.ZipFileExtensions]::ExtractToFile($e, $file, $true)
            }
            $file
        }
    } finally { $zip.Dispose() }
}
function Libraries {
    $wanted = @(
        @('com/google/code/gson/gson/2.13.2/gson-2.13.2.jar', 'dd0ce1b55a3ed2080cb70f9c655850cda86c206862310009dcb5e5c95265a5e0'),
        @('org/slf4j/slf4j-api/2.0.17/slf4j-api-2.0.17.jar', '7b751d952061954d5abfed7181c1f645d336091b679891591d63329c622eb832'))
    foreach ($w in $wanted) {
        $file = Join-Path $Lib ($w[0] -split '/')[-1]
        if (-not ((Exists $file) -and (Sha256 $file) -eq $w[1])) {
            Download "https://libraries.minecraft.net/$($w[0])" $file
            if ((Sha256 $file) -ne $w[1]) { Remove-Item -LiteralPath $file; Fail 'A download was damaged. Run this again.' }
        }
        $file
    }
}
function ModelHome {
    # The AI models are about 2 GB, so the ones from the pregeneration setup or the game are used where they are.
    foreach ($h in @($Root, $(if ($Pregen) { Join-Path $Pregen 'server' }), $Game, $(if ($env:APPDATA) { Join-Path $env:APPDATA '.minecraft' }))) {
        if (-not $h) { continue }
        $f = Join-Path (Join-Path $h 'terrain-diffusion-models') 'base_model.onnx'
        if ((Exists $f) -and (Get-Item -LiteralPath $f).Length -eq $BaseModelBytes) { Say "Using the AI models in $h"; return $h }
    }
    Say 'The AI models (about 2 GB) will be downloaded once.' 'Yellow'
    return $Root
}

function Main {
    Write-Host ''
    Write-Host 'TTD Megascan: how often does each megastructure find a place?' -ForegroundColor Cyan
    $base = if ($env:TTD_SELF) { Split-Path -Parent $env:TTD_SELF } else { (Get-Location).Path }
    $script:Root = Join-Path $base 'TTD Megascan'
    $script:Lib = Join-Path $Root 'files'
    MakeDir $Lib
    MakeDir (Join-Path $Root 'config')
    $script:Pregen = ''; $script:Game = ''
    $memo = Join-Path ([Environment]::GetFolderPath('LocalApplicationData')) 'ttd-pregen-folder.txt'
    if (Exists $memo) {
        $p = [IO.File]::ReadAllText($memo).Trim()
        if (Exists $p) {
            $script:Pregen = $p
            try { $script:Game = Split-Path -Parent (([IO.File]::ReadAllText((Join-Path $p 'pregen-settings.json')) | ConvertFrom-Json).saves) } catch { }
        }
    }
    Say 'Close Minecraft first: the scan needs the graphics card.'
    Say '  1. Odds: random areas from random worlds' 'White'
    Say '  2. My world: where the spots are in one seed' 'White'
    $choice = AskInt 'Type 1 or 2' 1 1 2
    $scale = AskInt 'World scale' 3 1 6
    if ($choice -eq 1) {
        Say 'Each area is about 5,000 x 5,000 blocks. More areas give surer numbers; 20 is a good start.'
        Say 'You can close this window at any time. Finished areas are kept, and a higher number later only adds the new ones.'
        $scan = @('odds', "$scale", "$(AskInt 'How many areas' 20 1 5000)")
    } else {
        while ($true) { $seed = 0L; if ([long]::TryParse((Ask 'Seed (the number from /seed)'), [ref]$seed)) { break }; Say 'Please type the seed as a number.' }
        Say 'How far from 0,0: 1 = 5,000 blocks (4 areas), 2 = 10,000 (16 areas), 3 = 15,000 (36 areas)'
        $scan = @('world', "$scale", "$seed", "$(AskInt 'Type 1, 2 or 3' 1 1 6)")
    }

    Step 'Getting ready'
    $java = FindJava
    $mod = FindMod
    $own = Join-Path $Lib 'megascan.jar'
    [IO.File]::WriteAllBytes($own, [Convert]::FromBase64String(($ScanJar -replace '\s', '')))
    $path = (@($own) + @(Unpack $mod) + @(Libraries) + @($mod)) -join $Sep
    # Default world settings; the models stay on the card because nothing else needs it.
    [IO.File]::WriteAllText((Join-Path (Join-Path $Root 'config') 'terrain-diffusion-mc.properties'), "validate_model=true`ninference.offload_models=false`ntelemetry.enabled=false`n")
    $home2 = ModelHome
    Step 'Scanning'
    & $java '-Xmx6g' '--enable-native-access=ALL-UNNAMED' "-Dmegascan.dir=$Root" "-Dmegascan.models=$home2" '-cp' $path 'megascan.Scan' @scan
    if ($LASTEXITCODE -ne 0) { Fail "The scan stopped with an error. Send me this file: $(Join-Path $Root 'scan-log.txt')" }
    $page = Join-Path $Root $(if ($choice -eq 1) { 'megastructure-odds.html' } else { 'my-world.html' })
    if ($OnWindows -and -not $env:TTD_NOPAUSE -and (Exists $page)) { Start-Process $page }
}

$ScanJar = @'
UEsDBBQAAAAIAAAAQQC6fsZREwAAABEAAAA0AAAATUVUQS1JTkYvc2VydmljZXMvb3JnLnNsZjRqLnNwaS5TTEY0SlNlcnZpY2VQcm92aWRlcstNTU8sTk7M0/PJT3fLzEnlAgBQSwMEFAAAAAgAAABBACxxFjJV
AgAAzwQAABoAAABtZWdhc2Nhbi9Mb2dGaWxlJExvZy5jbGFzc5VSW08TURD+Dr0s1OUiF7XFKyK2RVgeeCE1JKRCICklBoKJPp2202XxdNecs4Xgb/JBEy/EB3+AP8o4uyWFlDXBTXZm59tv7vP7z89fADaxksMQ
UhbSNjLICiwE2nWMaq8eO0ekPpA2To1c2TzbaJhQy2ZYC1yXtED2ped74bpAqlg6HMEwRizkbNyCLTDdYRfTlL7D7C1P0TxrgbQvOyQwWTuWJ9JR0ned/VB7vlvJYQzjFiZs3MakwMxlEXRCfsglnJASGA6DngOn
KJaSwkxjxsIdG3dxT2Duei+7ZIx0aSvQHRmGUR8TDWm85obW8qyHCqwVr4d+dwXaaxxTM6wkFlDArIX7Nh7gIccenINA5lR7Iet6Qo7/RA6OdHAqG4oqpUOeWULACE9XgxbnG695PtW7nQbpg8hHYNalcKur1Nnr
rlRe26NWVSpFuh4vafZI+i1F9WgkyvtIrWjvHDPiCLSLtcQVVa7Au1K/J53QQsIo/9nVmGcO+Opo04+gVnxtb2P4FTW6bh8e9cyO3w6u2m+k9vs2O2xqHeg+kNsPurpJvaXYF+tZjsrgM6uTCbcDw6dg7/g+6aqS
xpDh7EzECh/7EKJnmN8MHkHgMX+VGY3wXPkHRHnxG6wvbAk8YTmGFMt5pPEMI1hgPYfJC78Ca8F6SHzu87MxUmbeU/bq8VbYyrKeXvyO0fJXWEv59Dmm8plz5C8z5eIaHEwxX3C2hcEsqU8DWVZZPr8Bb41l8Tov
PchbZ1m6Aa/KsnwD3jbPbjH6gxdYinUBy3GnvCr+dlD4C1BLAwQUAAAACAAAAEEAOa4/90EGAAB5DQAAFgAAAG1lZ2FzY2FuL0xvZ0ZpbGUuY2xhc3O1VvlXE1cU/h4JTBxGwbjvaFUCCFFrWzXWCggVmwACxQK2
9ZE8wkgyEzMTELvve21rF7X7ave6IgeP/bGe09O/qfa+ySIJgeNpT0+SN5N3v3ffu/d+89358++p3wG04KqKErgUuDWUooyh8hgf5f4YN6L+jsFjImwzlO3RDd3ey+Dy1fQq8DBsNJNRvxUb2nHMPyxiCZG0/E3c
0sMhnhwRyVYets3kuAoFrnkoh6ZgvoYFqCDvcRHlVpgb/qAZbdVjgkGJO4sshpXB227b8lwFFCxkWDdz1/aOztD+5sYIT9giqaIyveFiDUuwlM4bj4Tz3VoJ3X97QUCCl2tYgZUENlMU65KgE79u+juTumEfTuoS
p2A1w6IiFg/WMmjZoBoiOs1UMbAGFRtwl4KNGjZhc15Wu8ctW8QZyqPC7kyaFIY9zrDTF5wGsWmHaGDmTM3MKQW+fPfOtAe1dC55pvqYGW2wT9jl2IJ6BQ0a/NjK4HVWGBTNEFXB38ntYYYSc4ghUOQkA7MeJc8D
HWY7w/J8Q0dCGB0JWzcNFTtwj4J7NdyHndl85nCSDUSChYYYa0oNDYmkiKRzzNDmK7bZQHC2jbKHI0u+q4CKVdgtmR5gWOzLoTLW/ppeFfdjr4IHNOxDY/aMth4XRNgwj/XQHVHFMMcYlvky2+SbA9JFs4b9aGHw
jOn2cDs3TEqLr202fDUe1HAAbfQwjPJYSnRQGTZPL0P6SSxWfrn4IQ1BhIhRMW7ZbUZEnJAO3LRfmzR3aOjEIYZ5VmrQclYRzXOHme7MS4rQraEHD1N0cT4imk0jzO3DFAPdWTY3bKrQkTui6r+ksyzQYQ2PoI+S
kZAPWsyQxy2ymGo1gCMKHtXwGB7P1sqB9AwnzTE+KOWlwnHSbfPwSE+Sh4UsRNFnXEobz/PSciIsHD55QDJS2tLV1dElEyo0DIGSWCaOp3jMKjhetlb9HuhE55AZEbFGyxJ2iBs8KlWqGiMaYiAN8AgjYsn0zhJi
/zySEVMKVGKGNBFG8HjAA3pA4AWDLSuXKmDO7Jn2ku6PySWbVYzjsIKThRKX3sELF57U8BSeJgqRZpFwR+VDuZroP02v09NZvfbgWcrP9oatDbt2KXieYUO+BncHW3cc7BbJUT0sSARH9Yh06W6mZFHJgroh2lPx
QZHsSRexdEzWiKH9v1MvRw0qOMN8hxghnshsVJkLMBNJeiqvGc0IPb9VkVO5ItdkCuEFLYhhKcG7iEqC+kKkMaH3UmMj0kmBKlI2BlV2Y53H9JN0YLXbTCXDIt1KtUxTbZCrSA/ayWVIyDxaCt4nh4XddyNdKcIm
07RJGXgiJOxhM2J58BFxk1XRZ3cV8+AslabKx2o8+JhqUVVVxVglPp2NabdDTWcyUOHB5ypO4wspvH0VZfhKxdf4RsG3kn7f0evEbS+6MWqOiIyztPzk0n5m+nYZYPrEB7gRoe5B4ZgjqcTcBMhb2DOeEEXgA3Nr
b8ZFM4/FuomXAQrpexU/4EcFP2n4Gb8Q32eggzw+GOG0LR/KBlQen/7vr/8/vDs3prece+1cKSEythmGSDZTT7JkX3cRGRRcZNh0R0EquMywdm4oKUwajG30HldCEvgcaZUqX+cgJZHeOJ0rvQvSVSE7veHS+AL9
CxCSdBOraq+B1V6H0ncN865CpdtKuvVexaKLZGZ4kcYFBAa5cVOfrUAItXgJL6cdsfnkuJSspy5h2U34rmNVn3eNd90k1rtvoLrP5a3pnkSd6wa2TeJu9zXsuoxlBJ3EHtcEmibRWltXV9kwgYPuoxNo3zKFLmAC
vfV/QK0n3AT6z6N0t7vWOziByDlodd7hCRw7i/WXYGypvwmP9/h5aPXkaAoWMIVRuf7ERSe6PhzBUcqMDGItHRSUmTrqsO1YTbZ1ZF1DvbMKb2M9XiHrPnjq6psUHGULb0GDW0F19juAEgXjdHsLngKDK21wvgyv
4ulMjtfSVZ6ibApPABdy6SxzZg/R+Bpez2DXZLCltVegFkJ7aXwDbxaBLiqEDtD4FsWThq7KQF3eZwqBR2k8laPDCsdKv4sFMEFFf4euJXgX79HVTbOn8YETnRtf0r8PnfGMM57DeaLKJ/iMfr863CshdDl+o7xf
wCVcwYp/AFBLAwQUAAAACAAAAEEA7YWl6ekCAAAdBgAAGgAAAG1lZ2FzY2FuL1JlcG9ydCRTcG90LmNsYXNzjZRdU9NAFIbfhbZpS7AftGDVUlDQNihV8TuICogUKzrCcIFXabsDgTapScoAv0lnZMaOM1z4A/xR
jmeTIGiD48XuyW6fPe85e872x8/j7wBeohpHH/olhGSEEWFI7mh7WrmpGVvl97xuWg2GyKxu6M4cQ3+xtBFDFDEJcRkDkBkyLb6l2XXNILptWs7EWtt0GEI253SSrQj8gowEkrTap1ERO2kZQ+7OgVhlZQy7q0Ox
uigjh0sMkqE5HUtr0v5mmkK9IiOPUYaoY645lm5sMSjFapC8WqqeJuGxqvAwJmMcV8nDtmZvL5gNzpA7z0NFHJiQMYnrdAH8Y0dr2gxT5+Bn9N7WdnidHGySTnGlUqlsljboPjy5RFU3+GqnVePWulZr0k7yDXe2
zcY7zdJa3OEWiWSKAfG7l19hyBaDtejXFXem7/ia2bHqfEkXAgNenNPiFIW0ym1n2bQdCfconL+SoUxPap6cN03Hdiyt7QVoR/GIIS3Kqu6rB+qh6pcnQZWiMUgjRSNDYyQRwbM4nuOFhHkZC1hkKJxGbXUMR29x
P3rfPUOsdqLIcHQ2S93YM3d52QOXNaPR5PZE1TR3O22196J6D64ftPkit+uW3nZM6yyw0NRsO8DHh3+r/9Fffg0Y5IphcMt1ySmdkGgMCcsMk/+VigSq3+i/UaqPB+M2PZQ+6tAw0uId0ldavDHXDvl22Lf0msjG
iA/jBs1FWj1GPySy48o3MKXQhaTkuxhUsqEuUko23EVGyUa6GDkiiKFEc4QsyKVCczZMqiBFkBpICaQCpOiFThEmFApkxQFJOcZl4EuPnxQ9xpsBcAH4FABP4pYPj1EOIveoMnWMa0E0dT2mfTpPrNgNK18hfQ5A
E7+jyPtRCHQwyOtQIJoKQocD0UwQmkM5AB3pRcNUdlA6d3DXtTO4715H2G8BrwG88nvF90r/gEaGfMxRyaN4SMV/AhWzeEp//6JB+mh3BkvEvkIFr5H7BVBLAwQUAAAACAAAAEEApm8rzn4BAABTAgAAGwAAAG1l
Z2FzY2FuL1JlcG9ydCRUYWxseS5jbGFzc21R20rDQBScTdqmTaNW6/1+qVKLGN8tBRFFpShYEcSnbbvUSJqU7EbpZ/kggoIf4EeJJ2tVKC5k5+QwM2c4+/H5+g7gCFs2DJgWUg7SyDAU7vkDd30edNyL5r1oKYZM
1Qs8VWMwy9vXFrIMRU2Klee7B1HE+3VPKhsWzBzycCyMOBjFGMNUV3S4bPHAvRS9MFKlK+77fYa07IVK0rD6n1Hisc/gBFzFEfcPIsGJwU4Z8vKO90R70PkhNL4t2NkvYdCxHj11F8YU3Lglda7hdbREMJSH5lXr
wwETj/0a5Ugdhm1SjNW9QJzH3aaIrnjTp47dCOOoJY695Cf/LdtNbBmy50Kqk1AqC6skHfKm6KdBIKJDn0spKGhab8NCiWHyvxwUIgHs0VINeqwMfQWMIzkTAyxiUuPUAKcxo1m0fjDMUm1gjiojeV3CeerswKSK
WJUXsMobrJsX5J5hP1GPYYFuW88rIkUOJha1yxKWNa5gTc83KNUK1slxg3AT819QSwMEFAAAAAgAAABBAE/oS3e7HgAABz0AABUAAABtZWdhc2Nhbi9SZXBvcnQuY2xhc3O9ewt8XGWZ9/OcuZyTyUkySTqlaVoY
2qRM7reStkkaegVS0gtNbW1B6SRzkgydzISZSdvA1nWxiqIrimhpRcptjQooIG3TclFBEQUvrC6rrLiiVXY/dcXdz90PLGT/z3vOTCaXFtbf9338pue853mf933e5/4854TvvnXqSSJarw35SCOXTm6TPORl8l8b
3htuiIXjAw2be6+1+tJM3o5oPJruZHKFqrbnkUF5OvlMyieTqXDIGgin+sLxhq0jMSsFnNXd3dilW20zko7GGrqjqXR7PhVSkU5+k4qpBMumTjO5U9HrLUWhS6c5TIHJfa3hRDJdsS0ci43m0Vw6T6d5JpXRfKai
aUhMehpoUTnHvKu6Z92iXfZYYNJCOh9Uu1dvWsdUelX3JNc96WQ0PqDQgiZdSIuAhokIk3bVBoFWmFQpUE+4N7HXEshFJoWoCpB9iWQMiLxLoDUm1VIdoDhDDLxxl0AbTGoUqD6MTeNWxEel5BLptJi0lC6GCAYs
MBIIdVV1T1dFu07LcNqpIq+Qq49aaYVJbdQOde2LpgZFBCWhqulqyAO1lSZ10iU4wb5oejAxkhbG1NFWm7RGHTictMIpndblqrdnMDwMMmvpUjGUy+SEkwLeZiWT4Wi8vWq7Tl1MBZOrcNHpChjEdNw82kAbTdok
BFk9bTHpStoK8r3RxJAlp1oj4G0mvYu2A2lQQD0+HPTdJu2kXcDsS4zEcX5PqKurarvMXG3Se+i9MjNo9e1h2pFzyElptZ/FNLqncpv7jEtFz3UjkEy7TauVdpsUFlt2Ya1OfVDMpLBXg8dRkbiPesmVB7FtlCUD
Jg1SFMfrD/cpZwlV7RL4HpNiNARDS1viDOdBcdOOvc1STpSgYZ2uMylJqZmGsE0t1sK4zA1N56Wra5e41gjTnOnM9wwncM59tF+nUZOupxtycXI4Fy+1rIg69gbh6YBJ76O/hmpAsWSmNYj2/sakG0XF2v5GMZ6D
Jn2QPgQbHbSiA4Pi97DzLkH8sEkfUYjXAzFNHxUr+xiTEdrQJUdX2v24SbfQJwAMRyKrh8Pi8FWh6SY+Q7fCHixTfOxWkz4l8tejqfVDw+lRcYdPm/QZIWzGw+mRZDi2WoxfJm436bBM5KdEgJEs/LMm3UGfm1wg
+0MbvEEmj5p0l0w6i9ScwO8x6V6Jl56UQOQsf2fS52kMohBmYjGmslxW1iZiMXh8NAGn2iXoXzTpS3Q/eI+mrWQ4nUiKknP9u8uBw0oepC/r9BWTHhJeS2aiQACD4dQma39acB8x6av0KFQRBwCqD80SeOQEx006
QeM4cCoNUcBay6fQt6ESPnFrL0FyOSVW/RhTa+gsOslZ3T8SV9w2bElakWhfOG2B5hP0pE5fM+nr9A04xVlIMeXFE3FrYzjdhwhxYejcm9rCfNqkb9K3xHUjERXJZjBchRCepm+LO3xORt8x6bsqVO2Xp+dN+p56
ut5HP6Af6vSCSX9PP8rkNbURDoTzeAZHwaqEqHXrqtZ5V32E1H9izf9o0k/op0ruYaik4SxSOovsVIr5J5N+Jtbm6bNiMdjZz+mfdfqFSa/QLzOZ3HaMhJ2C3Fs3b94mvjp9qt1Hp+nXOv3GpFfpX6ZUAXY+hNr7
E8khiS1XhGYun5k/r5pFpjOxvKt2ZgTyA/qdSb+nfwM3SYT1iMSGdVUbSojpNZP+SP8OExgK77HWJuLQ5A7kLoxS6XBcnC8Q2jDb7pdMXB3601O3XO1dZVMh7yr/JL03TPoznZGodl0ybZNbJ/C3TJoQZbqGwvvx
zGyyZj9H41Acu032sFfOCVqWSj9VV60rIY0NHJTzxDM3zHYeg/PhevFEehBPBheggklZe+GTsWA4HQRflmxfZLKfi6VCsJJ9VnxmMeDsVkIuLhWCKJeWh2bOz4TMsgnyE89FrOXzzhGAtpeQm8tMns/lOFZfYmhY
ZYOqGRY7xaXXKjwnJBXyQpPP5wtE2qpSm0YsiyrEPHTKYKm7BtNDMRFJhcmVvASAYeVUoVm4dSjHo4mG/mjMatgCzPZ8DnGVztUm13BtJhROQYHLphOre1OJ2EjasgHZsDpzr3qTG2QjRBz4Qgwlq0CbTG7mFoTm
dCLjLFODaFb9KO/MjMjqI9GkwajnuN7HK7hN53aTO0SZuc43mkpbCHH5KAq3JBOwiPRoCcr0TtE7arglZ5fEVFPRuVOOusbktYy6Tkv0M7XPsniWSnhWaeh8aSYk5+CuGYnGIlbSx+vJZTAqweoeCQ/Bykgt/gVV
XRlM9AcrayPB/eraG0v07UlVxivjPr6Cu3XeaPIm3sxUPLl3VzxtDViStfaGYyPW5n7R0RSPcDDaxVauNHkr90CsQFvxNhyePTCBBX6Xydt5h2To4WFLAlLdO5K2IwSoeydqtMq65uZUsLKuaalcmxvBq8FXMZHB
70Gl3B9Np4IQSjQdjKYMvgZGKmV50C4fggMqFKJE5LDJvWJk7nh4yCpBE/aaWI1lgk1AC2LRuNVjOU4kh28yGMl/O1LlSB/KFKtWCd++XuNULs6TTatWVSbZKfvJmeqNDgyguLxGaQv6FQJ7JGrEpmXPjFC2GxxH
D1aZqoXqc3+LKlOLRNfDfJ3OSdF1akrW7E6I+5RODecCVLodMXmvCo3OQQzez7S4Ix3p7OjtrEx1NPR2dqTgmDH1YI86GjAtErze5BtEVh50Xn2WwQfU0qSgAqMyohBzhw0yCW2hwr0xBzE1Owl1imgwlR6NWSsX
7YtG0oNtlZHKykWYjp5zVWV9U//kQ2rG0D6H8P83Jt8o/OepzLMN9ZqPD/IHdf6QSPKmKaFjXWKkV3J+AGmtezpYSfMjJt/MH5WCDvYRG52Bmg1bf4tw3RGLdjoNY1CU2BaU4wFo8C1MCzoGW3BeG4hhx4jNqdzU
yT9p8q38KZy8F3bkVMxzpG2bXr4b/GmEDaHW0ZeIWJ0N6eHgqpRED/XraFBQ0HHIoxzjQybfrsqxUUnXR5C++bNOV9gl858z+U7pz3XHuA2+Cy4TRy+TUo4GLksoj14z+F4Yrc3KLGwgqt1q8OdhnnI8KTqD/eKe
jhi+wLRazGSaFmfYRH1jf9YqoPnKyqnW9iWmgc39wfSgFYwkR4Py6gHBUy1CiAg2NTY6QTOYSAaHEkkrqN5DqAUpKyy4TQ4uwMlgMxZgj+nglsbGepHWAyKtB0VaKFk2GPwVpj6bi8HOjZKqMgEEBxxUUKU9kEPJ
guglwQukRyW4T0OZGchsBOHU4IeZjp6b0KW5sTEL3XGWXbNkkSRVppmyIhqH5Gobs8KbnBQ+UunEsKIzlEilcw/5VXaVdFy4bvPabTu3rA9KOdLZIVdRy8DKRVYcehyy0uFg32A4mbLSKxeNpPvrlgOajqZjVmdl
U4WQUuMOZQadvt5EZPSG/kQ83dbUOry/oan+4mBKpfm6kWhtKhxP1aWsZLS/HdVnnW0yTY0XNw7vByA5EI23tTQP7w+GR9KJ9mG0L7DdtkYoGfO94b49tkTaFjctbVrW1Nfel4glkm2LraXWMqv3gG+w6QZ7k7re
RDqdGGpbOrz/wGBzBggptLW0CqjFAbU1LQcx7A/gSCwDbDygItgNkWgKsXS0TYk0Q2vF8nBzb2O7MFgnL/XamlqwOAYvmLImGpeUdcCXDiMc3dCbSCJl1mGLWHg4ZbVlBu0ZATRWVh5ID96QRsirQ+E1EG+LWf3p
2WjuU28W2lobGw+kI7VYk5GScNKk5GQTc0TQBDDKv2gkuLi5t6WpJdwO90ijW4w5hCCVA77oNGYHHSrTxL60b0WvtTxDIRmOREdSbS1Z3eWKXeLYDblrm1ual7c0ZpUq52qdPK2zl6z0IYMoU+oYbHIsDIOO4c4d
8voxmLJLruaKSH2wsqUiogqupRWZ8ku9GUNOD1rhvsFg5cUVdi2m7k411lqRqu9oGIYRi3I6K5dVpCqXK0NWzz6Dj6HTnuK0QVUvBOFmo4mRZFC9CDX4BMqZqWiJSARlzklUtDiO8B2EVxr8GAo+WYy8FkkM2cuB
9wRTh+3UfbEEvEKiTjy4fDIEphM2G2ipMKteB0rEQGhWDBj8NebQNomMYnxBlTaDoCohQnwWLZdExH1YbUdQHNQKxkeGeoGRQrKDPGNRKxhacXFlUNJkVbsTc5UspR+VsBEPJ5OJfVayPrhotmCzSGjI7n1Y1j8S
Cw6MWKlUMCSgWGJfEMWlKEmFVHXEKiSWpPSEMVCRztCWrxN0w8ks36loxJKloFYfXCuaTWHHxB5ZqxLCSFJeNWKH2Gg7yO+1UnL0IHrQoLxAs8lGU460voG0uMOWRULtY/DTSHfr94eHhmNWKgPF7iXk429JE1Ls
o9P8bSk/np3Wjpy9uC6hfO4sIZOfkx2eZ7rvHbWv/z8hs7bKc/n7Jv+Af8jkGpb35he9s64bxfDfY0lfaq93VWP29QO/aPI/qtcKw4l9Bv8UddhIXEzMe8kfvjzn+lcu+7LBL6OpVNl6xYrKEiqg13T+BSqUqf3Y
ZjQnm4elU/fxL/lXOp82+df8m8z76CzepVH1gSZ/XzKatjKN6ntCs3V3OUysRWLrsa4bseAqmd5pFtJn6xL/JXMMwLs2r9/fZyn0PPQu/8vk3/LvwL/6BhHozqBtwcnSzmtE6Vn/zeQ/SNMtPbDwsEk1QIXc6eN/
5//Q+X+b/CdpREpn2UDeoshTLC6F8n/JK4z/47yM6zL4DdS16yxrWOqmYMiuli52fLbK4DOg2TOIuAEXBYbBbzEVrVF+JwUVwkPSMjRC6NoSC0fjKQUdssIR6FPTAL4UCHBfAV87Eh+IAduNWnmdhVCWrg2mcN54
PKzme8MRqfRShuYFJz1xkBRwFL4bkokqQzNQMa8R5x2MxmI2sWErvAdLfDhXzz74qAKqWAgmV29ZvXUbHDrzmmy7NM8uIlcQXWTPtvVbMCYc0xvaJZ80AFyLlIStupGYN6kQuC2sWoiCnjTy1MbwsPNcE5r9y8is
H4S0ufLdZhdK/x5kUynAscPq6a/tO2Z/zdl51tf5ujZf9l3HVDtLG3HW7cClmKeuvv6l1Qtvj3IIXbtw2ofAzDc3bTEEn7GtHpRm8uLHFoQva9DyuS0WHuqNhCuyHU5F02zAxv/xq94udMjONip5yxZGR1/M+Srr
60HG7bPENWCw9sp6OS+eNoHsRktUiQP61yRwgHQyPLzRQiMXSfnpW0VerRGBTWsytRD91K+1qDdzZ3nlbGgXQ+ZcaWjL4Fgs6UAeVmBrDoY4mOkPo+kqv9Y+LT464pwlQXQVebSVcohOU1uiXeTXLsKpVgtgjalV
0k8NDVr2DY3WqbKgng3t0swXqkxdUSd1hcxcrg6mihFD28A0N+j03fLlKsiZ3tvQupmkZNooGTxsFxx2w2L3UUBWPq5qKcUpYPYc9rbTpbaJ6eqOwWa7h1BxQT69ogxJpaUmaxYCUnw4hUZoZkNUFYz2q/SuFqJK
iCQTw5hWBMDOFqYXGbssmtILLQravWs8obYeUOlaFRM4s1ODTKWzCJVE2q5Beu3XUwDstWI2RzD/WhQe0ZSIAnbV3y+9JYqVvQLYC4FZo/UQHjhixRczZ/nO0JXTD4VVOZLhnXOKSM5Uj5iUNsrQtsI+syWO2BGC
1QVrVckl5YnySog+FFVcJ5BqLqmCYWz3aTu0d+vaTlPbpV3FtGjSoKLxvYk9VkO38hXYeBi1TzqRHAWhodyn53Pt0llku8TlYEQ+pXajyhkZPnelMGXhttFh6y+btEmee23VzNm10EoPJNQOkbzHp71Xu0bXdqOc
0uD2FTOw7dPbn04uzYjh9v/3Ynhn71yns8RkdsXjVnJtLJxKSc3iUd/n5fvViAQ5b/Z7tP3J2y3xSdeiTJXviCFd28N0/rlRQcVGpkaaSxpSZT7N1/KpjlgzJXFqBXguzHkuovnyVyUYl8ifg6h7Lebl3ujcy4Aj
9wtpkbpXqrsmX/HUfY3Cm4t/Hs2PnYsx+hG5yYP73uoTxNWPkH6SCpieoNJjFMBj+ZOP5x+jC6p1uS2uLj9GS6oXHKPq6oXHqN7V6g64qx+lwJP30HK5B9yPUenOE9TUYz81Y7+A+yQ1a/R1aj1Oy9Xmj/uOUcdB
N49NfPNhxZt8zm0m4XMJThOkUnCwEGevoIvAaYjqcW2halpFNbQJXCcwHqF6rRQrSkmboFby6Kif8R/RG9QJ8De1OQ6DfySdDNw/U73zUVrl3n2MVj1Ga3fWnqD1m/zBVnfto9QdcEdaPQF3qzfgDXjuoQ4M9YAu
w5pqzG8OeAVrMKDvbsGgZ/Lx4uO046AOTn580Ivr0y7ZwpHIRSLNgDfDvZKIt7muJuAOeI7TVWrBP0wKYD55cW1C8d4MploghqUUAWefpmWK0SryTkAiOhjVaZ9OG3Raqxg+g2bpDap/gzxnkD7fgI41+TMVm33X
WpI/ECB+ueY4XdOq12SU0GoEdPfux91teY9RL1QWafNlBvkBT6sZMAPee+hlDAsCBTJ8PmDWPUrWYKBgd2uhq7XI1ep3tRYHirFj/2Ey/MYYud330MaA/whdDuC1dYHCQDGUH/dQa0lZXqDEvS1QEtCPkneMLnS3
FmVxXAonoN9FuhubYOODxZDNWKDoiOBufIzSO8vcx2kv6P/Vo/T+QIHfGNyt78bi4/QB/yW7bfhNAdOGB/wn6Oa24oD/MPnKfGXF4/S3ZfnqdrBAG5toOWjiuqjMd5I+yXSECmphGLeJYdxWlp8LOySwQzI6IsgQ
2gfDx+iIAO4UTAdwp0tJy4CxgEu95QgJt7o7YO7Xbnxfy2EqhLV0BMyr6927Nx80xVgAuFu2vE+jHbLTF5jazDLzJD3AdJiWyuhhhtGk2woE7RjKpoJTdJLwe1wDRpHaoOAkPYUNxiaenbSi61WIaKNiakc46IDD
rIQNddJquoQ2woF6MBpCIHif/LkMraOP03r6JF1KDwD+CF1Op6gLHrOB3qQr2E2d7KOV7KdNXEGbeTlt4S66knfRVo5QD38I94/Ru/h22s4/ox3KSn9M8yaogQqUlbbqVAorhbmKa+paQKdC/BybnaByKjknHtse
vRGo9I5QNeYzFOL5q+AG+Hn0M7RGp/QEXKvw3MslbnjwKy09QxW80Ke8aY5ODy57A+7kk7+lcOJJD0KUBOxGOPQzNfh32xGqxPhZjJ+N3ITRcxg9F7lpnL4/h358+x2OVT+Q1ZEXTR3RLiUvD2n1q1B/yp8eYVoI
hLG9G/eGamUYG2sdsyirzVjFprqacXrxMLkfHps4XV1jm8GkDRSS9F7vRTC9BqFzt6JjkuuMxI4Hy8GPdp7CnQdCO2mXzRd/DucCWQ5JnHzJB8N+acEdVLLA/+o9pLvEuTvH6Olyf+goFZX7m49SXrm/5S4yPAA/
UO4+SoXlHgVcCKAXwEPl3qM0vxwOHyj3+9WqC+6W66J7Kc8vGCPlfuNuWVJ0H11Y7j9PjcvuE/zzFX6l2jCADXWgX1puHBW84qNUXu4vUfvOVXjz7wZ1/4J7yTCAd365v1SB56jli+8COVnv9RudUM8FC69u8IW3
LPgsXYKnxS77yR+5mwrk2W0/F9OzDsDjALjWAXgVYFLea0j+7KMPSrSQtvoRtwfgRYO0h6IIJdfSUxi9RDF6GZ73KsXpt0hgf6Jh9tB1PJeSfBGllY7KKTBvFbuK3UXuck9+frF7kbtYxfSL/H66Wb47OyZ4IRQs
Jpj3CL1cDVP41UN44BzbGsUiPxc76HWOxQbm0L+W37QHLKy6KTFOvz1FfyCavvQAlnrY6xiFD0wVAvr+OfQfXWrhCnf5TfPciRXeolBoDwZ9K4x5Xgzn0J/mufck+uYZiRW+0Dxv0TzvgMyrqf/ClJodp9f3CIbp
eVzf6So/QnrhGJmF83zzzIFxenPrTne5UEEmKAK8SOB940xbH5pm3DfSAvoAbaGDSnARck8g5RlSA7jUf+TStTL8EDmMKXC3A3dNYKf/0QLI5casSDsgLTlHsLr8OLs21rqaINs9kGmtOzM6xXqudH1KBR/Guo9g
p73ZnU469dc+qQ/Kmze6Ot1SVUnKQA2xQKUOd73cFtbfR96Au1NVTr8A5JAjqlL2PWQjCFABzIdQe5TnFF4LnfHpahvzOBee4hL7gLn1x8dRLd2CkuETCOKfRN64lTbTp5SQ/eR5i0zET+YFiI6FfrBxK3/KCVon
wAb4pREpImxWkKJOcGBTXfUpngc+eYFGmQrDXWfnPE+ZxwluK2Xk5DxvmVsl1wX30GIZSvrznuJgNv0VlLnLvJnk97Uy9yQTc5UsDyH93Q5XPIwQeISS9FnFwBxyvUX1dsBHIPwzrZoMheW4LOAWRycNpClfOK+6
lC88zotP8kUMBurk0sgzXOaovLXgJc7iGySm4461S0u5dZyXu5+g0ztdEMqSw2TWnOKVRGOUh8EqZJNxXj15fHu/e9VxW6SwvYA0lbdOww7ptK4txA8m6smCPZNgeSTt/AwXnIBCJI/852O8fucJvqy7ppQv158g
TZ2lepw39OyU6n2VGnmK55AaeJ3BOG85ztt2YNG7vWpRKe/CglK+Gsil/N4MgmvlAqfg/aDcFzRvqrFZbcuuhC0uyNoi78YuqNiOnOI+8L/Tg/Gd9hg7jtHF51hWDdzbYLpYJcNDMnSOcVCDV+yvGecIno7zwKRQ
q+F7InGDvoBi6ItIjF9CYL6fhlH0fIUepFdw/zVgv6WvKMEvI/ebtFvn9RD0JpH7XBnD8IkxmECJngvTMIDkX4fPkHYBNKj8Ia/MDpzu/SL8Uh48wdd2O3rY6Nw3Ofc2d2bgyWkftCNOw9CmT2kj2gxoZMhv67HM
cOSS1WKZDgnZepThITXUZXhknBM9Ow0Z3qmGfm91wHuc0xkJlvI+z5Rd5T4qs215tkYba0v5r2zdlOUJQnZbT3ZbZ7MxNqrVARAeXU0rfFj5Pn/e5FI1mVGlM34/Do3gqZblpClFQM/shgXZnd8vTCjKNzvY/AGA
9Hm+cf4wBsZUBjNiNl3S08g6CbHLysxS/liWc1oeKFCyzhyyI1BQn2tnBdK3lsEPPu6dqoPJA3rKzOk0fdVKsRCiLo2S5zh/wg6B+VL/qxA4KiMnBJplvlK+zbAJmCgsbW/FkD/jv2ScD/tDux2FY/Y5R+GYveMw
5cFFUeyU8lERm6IJ0K4xhE3gPnOK77ZdTalp4gN1pXzPNL37jvN9atHfjZGnzJdlHR3rm73KRuXFwD20tQyBYCzjrOUwVqyGBqXICngbbhYdvnSzrRXP7PCcrSfuL+Uv2pvZuIvdQPWpGq1hnO93NnIILPbMNulQ
WeydZVIM2ZuVx5eViB5qQ7J8xG9koqI996iaO247lh0oPVkXky3qbbfKhEwju3JcrTxl26WYYq2QzU4/rqafzD5/XT0/laskU0ie4m+ibBvnZ6aqzw3IKf4OIR2WedT4u+j1DMlSorvvYfBCDWIfhpPV6efVy6Kv
Uj49ikrwGHrD4+j9TtBWGkfQO0nPoOf7HjLzG/QEAtqTvJC+hg7v63wQ44/SN/g2eopfpKcRDL+lGfSMtoy+rf01Pasdwv1O+o52N31Xe46OaS/Q865a+p7rMvq+62bcb6EfuO6gH7ruphdc99NP3EwvuN30kruY
/gkqfNndST9399Ev3DF6xb2Pfimh1/UrCk5Qo/2OA2E154e8+BZ9R3Vv6OFOv0V3uAT6BnW+TqEJ5P38WdZk0fGgMqZqJN8W06XeJZ2R/xHtwQnaYTez51gANDSZSMUqE+haED9Q0t7pQu+UhRhNUNFfSjTvLyb6
Ovmk3nhb6UynyG+/ZBotbdEEFQA4Y5W8F5A3WDvOUAL4a5Qo5qlyfBqm7JYtirLyPjuiZ5p8W//vb3qV2vhc+Jp9n0Az/g6QzrWTy76/7Wa5eMbbsTyJ6n87pqdg550D2zsNGz+tAj7oJuZXySd/IeqUzWH79QMt
LSpaMjCHfzTO/zDQtaTw0BGJfj9BUx+awy8dulOefjZG/lC2y/p5bhNjd1m/gVBeVbVcvrz2mOcq6Failb+ucPqVQbRvQq6mGgFzca3rCf7ncX5lxxgt2PQI/6sCnuTfM6ko+xrRcf7jw6o4L6RinDy32/gdYK+h
4/g9laChrqY/Kso6aVfq/Oq8SXb9Pvnc6LB7Pg4qR/XWVI/Tiw9M6yiO+DX5VungDjrN5toa5Pda/DtKJTUq1evaGDW4x8ipuBfLK6ib5O2TvHyqlYda52Gc/3O2l1C3O2d1z3UtWcU4YegdnnA7GVoVOa8JaJeS
JdEaKfFOS6vwumoV/qxahTeRNEt5AgmzVGNky1LNJQmyVPNIhizVJFECmNfzVSp/eBqdcnJr1erQNVqtgmooutNanZJLkfYucmn1WoPWrF2NdUvVtVVdl6u5Nq1Du8TBWuVgrVXX9ep6mbp2qesV6rpRXTer65Xq
2qP1qg8UXlCeq/WhU0b40CKITPvocs3CPYHnfq+BsDpXG6D52qB2rRajsv8GUEsDBBQAAAAIAAAAQQD45oUOjAMAADcIAAAZAAAAbWVnYXNjYW4vUnVsZXMkUnVsZS5jbGFzc51WW1PbRhT+Fl9kHAHGGGLSEKAl
1BY0Tu8XUXIhTaE1JAWXJuRJ2FtQYiRXktPLb+pDM1NPpzz0B/RHdfqtLA9giUynD7tndfyd71z27Bn//c/pXwC+wLM8RpDSkNaRQVag8Nx6adXalnNU25VN12sJZNdsxw7WBVKV6v4ochjVkNdxBbrA1Ik8svym
5dR2u23pL6ldIO1YJxTF+hnZXuDZzpGpzMd1TCjbTKdtNaXSTOooYoqa76nwBcSB0k7rmMFV+v/R9o+VutDn6wZ2u1a3/SBkm9VxDW/QZyD9QGC6PhRRg2rzCuZwQ8O8jgUsCoxf5KGxb/8iwwS3iizLWzqWcFMg
F7j9uAWqlWFitZvVeIqK4G0dFVRJcGz5xxtui9zlSwhChys6VvEOU5U/dK02UzWS0ee8PTp8LpuBWT0QGN2zjxwr6Hp0szRUo7V4gOumwHYlro9rDoYLnljc6j4L2E9yom47cqd7cii9hnWoWqGwLYNjt/XY8tgS
gfSYm/W/fCcmcmk8KavdFihVEu6HPVJJriOvn3txYHSWtsByTHlJYa8SmBSUQH7P7XpN+dBWZcmHP91SFOySHSI2XT/QcJfNedGcTTF4iIX7rhv4gWd1+kX1c3ggcF09NjN8S2b4fsz+ezHVg5gQ0LjGuApcJa7y
RBZf51HHtoYdHY/wWGD+LBev6wT2iYzqEjlijx0OfAu8Ol8/23npvpC1PnDTcloq5brrvuh2Em41btj4uSMfSL/p2Z3A9c4DNtqW7ydwPHu99wtvMrpdAX3LcaQXUqqaplVtNTTiE6wRjpG0Ehq+E7j5n1LV8FTg
xuuhvMk+GLc5t0b47DMcexyjPBXVSAwlB2EoOfogcIvnEdT4zSHHcz60uo0U3uXpE/6WpVww/oAwVnrQjNUexoy5HgrGbLqHkjGb6aH8ihiB97hnKYES3uc+naFz0LFyBzoEnSBy+QH3D7FIuHK0TI0yHE8bv6P0
J64L/JRu/TpEO4NJzs2PIpt5SqXVjFO8CfwWi2GSM3IxAbwMDDMr8Co+jsALjEaVL2esnMJIQgtmNohjLqLOMHQtHgWHViJ0LAlaZMnj0EJSADP4lEEOQ0tx1n69P+PXNZgJ7OW4SQZrodHnWA/lHdyjrCATddOg
l6bCSznfR/0uuh/F+BU0duIG/wY8xJfYxBa+CZsgRe0d7KKMPcpvszns4wkOMPsvUEsDBBQAAAAIAAAAQQB01lE/rAAAANwAAAAZAAAAbWVnYXNjYW4vUnVsZXMkVGVzdC5jbGFzc1VOwQqCUBCcNVMzkyDoCzrU
JT+gYxQ9iILs1O0lD0tMw6d9XIc+oI+K9nkI2sMMs+zOzPvzfAFYIXRhEUY3lUqdyCI6NLnSk6PStQubMMzkQ0a5LNJof85UUhMsyTCebn8v8UXe1UKI00wQ/LhsqkStr7li0brNjQfB27HppjTGfUL4n0gIRFGo
aplLrY20TQUHIHRghrhMF7xg7TJa8NBr2UfA7PMlB2LgeF9QSwMEFAAAAAgAAABBAAo4JZGhDQAApCUAABQAAABtZWdhc2Nhbi9SdWxlcy5jbGFzc9VaC3gcV3X+r3a0O5bG1moc+SXZGduyLQk7dqzETpBiWzF2
rESyg2XiWCHEo91Z7dirHXV3ZEe0hQAhUAolDdjgJKQ4pphSWkgARwQIj5YUqAOltLwffUMJkEChtC6J+e+dfYx2JUfBNm2/JDv3nHMf557/nHPP0ZfPP/voYwC2ifY61CASg2agFlGBOSPOsJ1P2Nm1A2l71BHQ
7MP2uEC0rbe3t71XztYNzEKdQGTEzQrUthX5hoHZkl+bs7PDjuQ0GIijkYvTjjuc9rlZW2HuXAOXBHvYt9dhHubHsMDAQiwSiB+wD9lrM9xj7a6hA06Cy6Ldbtb1N3F6W/tNdWjB4hiWGLgUVljh3WMZJ88zhlw/
L/W6ZTA4a5mB5WgViNmHnJw97BR03q5t/iSgbbkDvE4b2mPoMPACrBaYO9kGrTe42SSV2L5r97aBPQJNfVPIu+RJlxlYi3XcP5+2czxnUduUU9Xhm44du1fbvPDYvfLwKwxcKU+ODGzr0Tb1nX5CMq8ycLVk1l63
e9u2ndqm06ef0DZ3dnZK2TUGNinZtdt6tu6QnC0GehRnYOeuvfu0a9TsfGenNNc2A9txHWWjjn2Qtmmq1KsrwLAXegzX06ZlCPptPy0FfQb6JZQReygvt9xl4Ea8mFYZzdhulnvOm2LPwfZBqdqAgT1SNX1vz+7+
2+QVN6dSKa37559+cww3h+2tIGyVvzoGBWb15rxsftTNkXypwIJUxvYtqpW0so6ds0a8sawvT9fxMu6ezI0roY79NH3nleusoYyXOJi3vJSVcQ45GWs4xxWUDwksLi22Drt+2s1al69et664pB5JODGkDAwjXbTH
mO9m1va5eTpkjZcS2NHWV+mqXTPhtPdN3q7LZCQeMHAQGe5sc/v5be19FTbZ43BiHfYiK8PEE+gPnz7g59zscFc1Z7DyrCn3bb9Jx2/Rgj0+1/ou7UlAm1MZz8tJ49lW0nFGV1uH7dyI5SUcO6tjTKBOcsn0nZyO
w6SVvEAzZTQERs87tqW20vHbNGWKwKVy3oiVT3s5Rxr6d6WVXyEw+Gvac0YWFjig41UCRr+btfPWHjdH1HW8RqAj5Xl+cM0hd7jkVKutlJ2gCekeSccKvFzHa+no4VnWkEPfSVqur+N1ApeEJluU8qJZSn5PYGng
e9awk/UzjuVkvbHhtJWigf20YyVcf9xkAqGObyzp2O/lhscyOv5AYEXWzuW8w9YhO5Nxxnmof9hxslbelwiEwuBuOnYF0/KopOenrTxV45R7BMwAmMJmBWzeyvgqcHJjoWXM/nkTEana2xiRu91DTjbpZKjXMUYZ
L0AHcngvKuuoULISGTeV4kn30R7BuFKHdzBvBCt1/BHdPefRHzhHmiLYSCllQpPHPsh99qZd37H2un4ivSpvJey8L1PEuwQuo4lfTlNk7IOORWvms97h8QABS0YAVRsat9wEeTL36Xi3QL2cJCe7CW7yHl5j/brp
k8V76clqrWUHELq+ybeSiv0ZodpquznrRjvHt4UmeT+BVlcu3ibhUdXVlj3kHXKkgzl2gl73EHNeMC0QyJkMEx0fpCB8utrGG9XxYR6lFqvMNzSu4xEGXJaOG9zfRFRq9Cifz602M6adDZnpYzRTjpcbt9JuJlNS
JkB7tfJTBYY0SdHRH6PR1Ww/zZyb95lXaZsxAvZJSjJhX5SgqgD4NE+v3MlETCr2GVp9wPeyjrXHHpI6/RXdTe4iz+ANpRLSCoc9L8nTP8fpIamOvxZoLKSTURmtBbM8QWzUkjA2ujzwbyh5ERMSvdU6SD9IeiM6
/pbhMcz8JE+zLZ8XKAeywkPH3zE8AmiKsSkX6PgK3XTyglDkf02gZRJsQ460Q2m5yQrjgEx135Sp7lsCj1+wVPeb5FSl1VksBL5j4Lv4BxYGPX19xL9yClPGgDuctf0xWRCtqhB3Vz5H8rdrE1dpW70kFzT0uVln
59jIkJNTjiMwe8C3Ewf77dEC3ZCxR4aSditd1HcTrVdPV4n0xvDvfF5vGaxaclUVZ2MVZ0MV58oqzhVVnM4qzvoqzuVVHBaQejd9MCh56wa8sVzC2e7Ky9YpK10mjcgI2clI63ekbfIx/Fd1HSXfdkJyLd+3vJ+z
R/sdP81YieN7DVH8UlZxzxj4qaLOkmKKwU8kJWokFTHwtKJqJRU18JSidEnNMvBjRdVLioX/jxQ1R1Is+n+oqEZJmQaeVNQlkmoy8ANFzZcUK/5/U9SiOtEsWmJisSGWiEsFlpVdz80e8g46a/uUhXgBm6+y7+VY
XtSPhKnT4YgqLAruu4OpS1qjz/MOjo1OUSNNt3DPOF3n1xIGR557bXu1dCvzywDfObq/0ZvNOrmtGTufVz1N0IJoEld+JLAxsYJ1wYzuHBOrBJaceypf5GAy1tEv5rEiZYKWkc3vP5KqwT+hAW+QPRc5/0zOLhYF
EX6XRLoj17R0PPYgmjpaOo9hVrPWcvsd3XfWiJNnn2x+n1r7L/ydo2Y3k2qRHRz+lVQ9Is9AE6LxDF/UOtlRFDZ/L5/+GL8jHc0tjWL1KYgNmhzW6HJYu/gY9PjGk6iNt2yIdjRpjbjjFGL3YXNHU21x3Fnk1zdF
T2BFUaKo+ZSdwpyOZv7o+08gpp2EFinrOo/qgKl6HtLsHV0M4gAy/EqdG6A9g0uF6BG/RK/YwqCUzVVB7wQXyqXrI5siG7QmLa4/iFUdHc1URbyLqjfinadgqnOTLccRvTMi7tRoqK8trjRUlpRHMEbLhqoVolUa
qkY2yoUDl/Ir+K3teARNDynY5B6yGwXytKIfr5NRFkwXT/F11Cg5GvuYti9CxVpi++M7qFjRGkll2uXStN3HC3bZs08LZgZIhO+gZg+eRLQRR8vTa+X0+ALOlT/1atISuaVxojQn2tEc36KAKnAmEHKWRaxngP2Y
DRtXYYhPZwJ38fce8mgPsQpzzmIZtBhqhBDy+33+K8RZiBKztsgkN1riRgrcs9x/iuXLp2LWnN+eCy+CnvGZTST4PyiB/xBDSoL/2qgCXwJ4F1FInsLSlMTIXEGMzJVH7sNCJQxksWS87UTIE5rj8SKmdeTFToRg
fxir1Jo1arvL5XbruV1jYaepsQ6CbZDK3YIteCluw614FWnp98/COMtsUXmvmqnsV1MTNvVz2M+cionzw6Rp5no2zhi+J4vw1awswPdgLAxfIz5bxC8+S8aYedeR+ybB1VaEy5LieBivAGW1RSyI5QY5Z8lxLCCW
nYFkjbnh6DtCcfswNhYECuUXSpS7jpwrjgeo+R7mspfgBtzEON6LB8iTcbwb8bN8C2ZmN9pIPy98zzPmnkccz5/pnvNm7jOxGfvMD0s+c0VVvidmsxpxt4Q5LRO0RejvR0vgJ7FiWNfGFx6f2onaqpzoYXQ3q13F
3eohOEPPqD/ywCSP2ayS/Rrz2rInTeEnfeyT+tGDncwBu/Aa1gP3kCf9JCP9ZG7psrHCZUkqTthkeoWMwkUXwRkuhoOVs0I0fIm2SU9QbLKIsvrn72zP5UE/Kj0ajxeyjhs8GgrKdDH2u2Tsb63IN+npnnzmm7IL
dU/gRaRiUcr04+d4GLazLbkOHdiBbeiFQ1o6xFpZACy44MFzcXCdXbVckuFtQ3jLBXUX/HUipj8uYfo040xi+rZSVqjdH7+5UK6Zik6W6QnsCBV7LRK89eHkIB99VVpXvPoh2MtlYKtcPuf5lYGbacAtTAQ9rMKv
xeuwFW8hr1QGbrwIiF34tHxxPGvmZeBTpTfhxQX0PxdCX+EnZJYvwB9iTMZ/vQTwxsmPgzX94yCbNlkrlBuMCdxQ3mjJCawp9BbnnjUzf1mimsaNbKGuwvW4mv7yQtyNLnwE3fgM+aWS4+r/Jy/C0pnvOWXn8htz
r6dLyWWsUHKMhlrMRrFgqsYxWdk4yh5/8QR2BkljS9GtBlXOmeQExS5/+qyxjl5wOf1gPXNGJ9vGK9jBr1NNxZdRdxYrp7rveTZ61Y3KhawJnguCn5Qi3Ci82a8udAqB4ZUpvydN+e0Tk9L37mBCkL5lwJkvmZy+
lXjaNj6oKM9ILMXPeM795wClnU9bB17Af67Haj7ma/AK8mRY3izDsjrt/t9M5XMvgp5zpikSyj5ZUSTMmrFn/LQUnEcLnnGgWM3JHu8DRexvImz1oV5P6wik0yX35sbI9ydH9I1yzu3nKueW8zFvJf4rWMytRIp0
qc+v7q9qpqp6/teRuvB/z2HK/I/in/TErZD/QwDEwo9i7z5zn3lLxLzVvM20J5B4FC7wCEaUZNTMRUzfPGTebr58Ar/zKF5Zlt1hvloz7zTvMl9v3qpkbyjLft98k2a+2fxD8y0F2ZGy7Kj5ds2817zffKAge2dZ
dtw8ETH/2Dxp/onS5E/LkveZf66ZHzAfNj9knlKrJsqyj5gfjZgfp+wT5qeU7C/Ksr80H4+YnzU/b55WO36hLPmi+SXN/LL59+ZXC3p8Xckm8I0P4tvlP3OuZ28AWGjAMrpUG/uEtUhgAy2xCcfYL3wYN+BL2I0n
sY9Rc5swOVfDz5RL/hz/yW+Uo734Bf6b4xTqxEJEcAb/gzOF0bPFEUEqjrTSKFYa1ZVGs0ujeGk0tzSax/8snrWMerTRC5ZuWcDzW8QyNjO/4Hd5VBetYqVow8JfAVBLAwQUAAAACAAAAEEAfvB6TJkCAABRBQAA
GgAAAG1lZ2FzY2FuL1NjYW4kU3F1YXJlLmNsYXNzjVNbU9NAFP62pU1bU3uhqKilXkDbVCneL0FRUIcyFR3L8KBP23YHAm1Sk5RBfpPOyIyMMzz4A/xRjmeTIDANjA+7Jzn7nW+/c86e33/2fwF4jfkUIogqGFER
Q5whu8G3eK3LzbXaB9G27A5DfNYwDfc5Q7RcWU0igaSClIozUBkKPbHGnTY3a03aJpufB9wWDCOOEBTJliT8rIoMsvS3TasuPXkVo55nJ08ixlScw3mGhGs1Xdsw1xi0ciOMWK80DuX5WF0yjKu4iEvEsM6d9QWr
QwrGT2Koy4CiigmUKDVB3q7DUD0BfuS+d60N0Xb1ykcKKy/V65VVytO/LNMwTLE86LWEvcJbXfJk3wp33eq85zbvCVfYdEWhHKLeK2qdYawcfhOdLjGkmtbAbos3hqROSn3TEk0JLwvHXbQcV8EthvSxFEjmQQez
85blOq7N+74sJ4EZCpZN0rf1nQyDQitNK5eJ40EKD/FIwWMVT/CUoXSozB6YrtETgcKAjCS1DvgZdo9mYphb1qao+cBFbna6wplsWNbmoK8PF2M4cOVLX7wSTts2+q5lHwUsdLnjhHB8Ov32Yy8oqDODWjdNYXuU
gtKJ+81XQG9+6r+SUfCCYeJ0KPH6YMzQCEToFUaRl1NEX3k5IZ4d9axCK4YrhLpKX7cJGZODov0E00p7ULTiHtLa2Mgecrt0wHCN9jhZ0Chdpz0dJWYQK4gRyJF7ko4lW4msBCraPgrA96H4HA3TVAj4AvA1BDyB
GwFY6pV5JbTqPi6HoRmpuhmgi4SV3pj2A8q3EGjmn4pioEJC02Gso6HQ3DA0hjLZCCrQPFul4oLKEA0a4bfBb8I0rSzF3aeoBGq4g7u4B91rU4Q8VcxSTZ5hDi8x/hdQSwMEFAAAAAgAAABBAO3P2wdZDAAA5RYA
ABMAAABtZWdhc2Nhbi9TY2FuLmNsYXNztVgJdFTlFf5uZnmTyctkMskLCSAOkOAkAcJmgCRoQhJg4iTBJIIBF14yL8nAzLw484bNbrZY1C52sXWpiqJtWrsI1IYhVGtbS1ur3Wy12+liW5fui61KKfT+byb7hHJ6
ToG8/Ovd73fvz9NnR54A0ExbnMiCRYJVhg12gnunulutCqvR/qr2np1ar0Gw14WiIeMygsVXvkWCgzDbPJQwQuGqzsFwyDDUnrDWoUaDesTW2ryxobOxbbkTEmRBNJdg9bWIm3mEwojWr8Z71WhVJ39KO29IqDFN
HM2X4UEBwRHV9hoBPdpvsmsRW4qMIswiSGLLH2WJbD6/v9zvhAslgsNsltHXwktb7PVtMP84MQ8XS/DKmI8FBNe4Vq2qMcAUYnoiGhSSNZW3OFDKR3iuxbyqNxKKJgzNlqKDOg9/fDLKUUGYFVF3aY16tFc1toaM
AR7FDTVqxAkKaxgYZ9JpxELR/tpsLMYSCUtlVGHZqG1NswX0XjWsMf+O9vYugicwdavWgRWE3LKgd8BbtmxFUIjlxCpcKqFaxmqsmaRUymDSbjWc0Nr7CAWTxRHbtU7UoFZCnYx1uGySo1PSshH79FhEZfte4Zsu
z3TttgemxkptBhs4UY8GCetlNKKJNZoUAOzkWIK/Rb7t02+Wc2xuwEYJm2T40ULIHz/SkYgaoQgb0NmvGWMTxTdRgPRyraASkNGKNrb3gBo2hNv9IiA3s6XGz3cNxPQ9IpKd6ECnhC4ZV2ELe12P9VfFw32rdrIt
+vu12Aa119Bj+wjZzDy1RCjzTWDdGFbjcbbG1Jvs1asJeV0DmlfYwNunhsJaMAfbsF3CNTKuxXXsmam3OFy1WEzn3xW+6WYKZNDAtF07dshQ0cNJxXI2qok4m2jWJBONX8hGEJqEPhn9GJgcHfvihhZhT+kJtpyS
uh3SqzYzd4Nl0NSIGVs7RVjuIizyXVBceECIiLyKTrky6v1MoTSIGyTEZMRhjLpusiScBINiFo6KaMgUUw7sZnvu0WPhoJB6r4x92M+xrzEUheNTbo2Kv82Jt+CtEt4m4+14x6RIZEDSTB85BtVYXDPxKSNnv4R3
jgptJlZDLKbuC4TihhM3wSKS+2YZ78ZBjiuTVCqpM9JqycGtuE3Ce2S8V0jvmpCuTJCdpQaDHkb298u4HR/gtFMHB8P7GuJNeqJH4M4lo2Fg3ulLRHuNkB6t6tJTBzakF2pz8CF8WMIdMj6CjzJ8j99p1CMspWqI
sMzrNScs2ij9db4LIj9RiHGCtUK7u2TcjXs4VeN6jBUq8WU+KgK9HvfKuA/3sxdjZhESx/3lgUy1hhHwARZ4bKtDG2T6guFhGQ/hYcEwtF8zqw9XmEP4hKgwQ6LCbBMVRpz8lIxH8Gk+wmklHOQvnx4y2VycPivj
c3iUQHv5xy9Wjso4Zq7sF7PHZHwBw4KjpnEtIq52SZyQMCLjJL7ISTgmZRfnvxrimLb2hYR5Z/v8ot6l2EY5BcRy1WYubazfE4TiyRuBUHRX+6CwuBNP4ssSviLjq3hqNBrHzm3gT1zkwl4OIh6s8GXisD0wE3Uz
UZI4JePr+AYLyxkZHAetyVT8Ex2U1o/h8WnCZZ2GGjM4mLwG42SD3xvRg1o47vWJaV8oFje8Ate9BhfjOBfsPm1PumjHy5cuXSokeEbGswLubXHNSAw6Gdu+I+O7qf5CjepdfN0DC74v8Oc5UX78/owQZcUPZTyP
F1gXwzT8Cl9Lkz8TWE1VpXRzTO+PaVwFhDw/lvET/JSphHVhkZWiW/Gf504G09gbnn1WS7U2SfxCxi/xKxE56m4T1DNZWGDdrwmrcsviNd6gHtW8oai3LO7973/KoiKpfivjJbxsqp4qrk0zYPKrMn6H33PcmNDL
7UddBsyauVuYVksO4Y8C1/5EqPRlTuLp5hE4cAh/kfFX0cXa9sRChiZk+7soFnax9w8Z/8TrQh1uIxnKfDNo86aM06K82ExtxM0zIh9f9zAORERfeU7mXCVO/4i6V/SiTU3lTR7YEXGQlcD9MQuQbxq9LFhWNmpw
riDk4BJJ2Wa8TWSeLiGCO+XIJJsa9IUT8QF7/cNj/Sy5ZcoXfG0D+wZ10cQ0dDQ3MLSPtqFbRPdnAQq5stpbGzo2+tt4xrLC2sgZxKjHmaq1JSI9WqxLNWE6l1Otd1erOpieWyNsS4nmMjJkaMgkmset6vRI4y6s
eW+vZkJAXKL5k7qqsR2CHFYjPUG1lFu+0uUCxDLmkkDZyWeXmfCfMRDKuaV0duqJWK+2wUzQbLG7VBAl5LRpcaNVE/oymLnX67oRN2LqYKtmDOjBuIMq2ZgksMNBS5gle6lDU+N6tMZLbqqaoRdoyrMTv27qaYVM
pVTmpjIHXcrMGjh6veTV+8Tl1elHyhY+vFYcrpFpAS10UB0X6w2JcNgbMwsPc3IQd+OzFnvVHm6wmEBY6zNEphq6oYb5er2TGmi9RI0MVsTqlo6LFIru1ndpacOl3iVjveldE2VPH0wpvolrJON8aUDXdyUGMzT2
M13s2jf4P7wD0iQa1XC4k5OyllXa4KSNtEkiv0wtdAVhwbTTAdP7zFbtG1UoJzJx9sz/X70L30yxPP/d85mEY88fjWox89lgVuBUeEvUzqE/Y5ngajY6lKiDnyAXZBGJ+ME57/xHWYLUYSznQpDFAJSFYvLgUQa+
AjGjQp4rE+ZF/FAn8V8IvDKLVy4ygQewVRwHHeUBUTF/7eaiBw7Rr6WPtvFMsFhxElJ3IbJn36weR07gJFzdlcNwV7pfdM8bRmF+FgYmjo+j+MgYXadJYQ43VXOZGpetNO0EsrmIA5sWFWKOnsRFDV7nHffC4Vk4
hGpvIcp4IntHcAkwhLJjqPQstz2OrG6L2IsksbKz2yqGN4hhEmuPmMqOc/Qy/flUwqMcWM6g0OpWJX5VZNNsNKVFeJAbDcZhNFUkcXkSzZZhXDGENQFPfRJXerZWnkC3BZWti4dx/SnkiF+tQ+deO4bexUmERhAG
hsGSN1v53lHTfDmsZntajAoWBFjESvp4vYp3ypHHq3NRyaVqMZbw3zos5cf3MlPMAljbJLT/G3n85X+uN6EwCX6bM0EW19LCZIrYrK9UWFZ4EsPYU1dhXZHEjetO4qbu43hX25y7saPCLpaqrYrVqLYpNsV6GLVi
bFfsYly+RDivwsaHDij2/EIMKDbxZZedwC1Z2HrATkPnnj9g4+9TS0bwPnBP88ETuDOLvbDQIuial288DGWJYk3iY+lrVr7w0kkc6p4zd8kJPEg4jo/XWPOLUG2zVNtdayVLdbal2qk4U7uHybJEcZ7AJ7O47XXV
5JTkPIbP5BOC1bIYHjGHuXPF+POKrOQmcbzGVeKyPI7Hk/jS3cgvcaWWv1aTN4SHFPs98LBjPN9kj8xN4lvWansS317tVpzWHSmOI/geUONRsu+HXCwp2Qf1IVhdawtSu4ozWK2McVNsRe7iAkUp8YzgB8ICP6rJ
K5aYYJFbu60QP9N710oHsqkkr8Q1jJ8Lvi+mYrPEw1E54VwSv+kcxitbS6wlOSV5w/hDCcfKnw84aejsG3xtGH/jr1h7bRhvpIf/GsG/zcg6OhbRj3DYACs5olfBjUtRjGoOo9UoxRosw1r08O8B1GI3B9Q+rOPn
2eV8p55BoIFfNev5LdPISjThFJrxHDbgVWzEG/CTFS0MHQGOrla6mLvyhWinRbiSKtFBdeikVnTR1biKEriWbsZ1dAuup9uxg46hh06il55EE52CRs+gj15AP72MATOUH4DrHEe7XaI5RBJu5dYIZ5BDp7H4NGyn
4T7Dip3G3HOYD+foIQmHiCzi6DlsgWvqsgQXf+giTpSzWAgrJ3O95Rz6OF1mOCmxzkyrANlTTnAOXcxSWhkGvG6nqP5pQHiCoTKXf9/ILpyX8uBah8915/2QfEPILXYo0sFdiv2gvtbJq/dBVuyOAUV6EHNcxU7F
enBXsaM/ibPs9RHKErhlLyBLjcyOLSCbPRUhNo4Qxe4O8r1wkqTObluJbMaIiAdyjjt9NkMy2BIytmIBuhmMt8HAduzHNaaR82E7gyKLn8HNbZm1nu3BunDbk9ZlaRrRiyo4sw4WUm4vD46YgyTlPToF92thZc8L
1peQL2UbtmI5j1ZBosv5bIX5XUzNsNBSWkYrzfkqc15Na/hHzGvN7zoKmApYGPTqOYqKqQ1J2mx30JXUSVeh5D9QSwMEFAAAAAgAAABBAM/NMVmdAgAAswQAABkAAABtZWdhc2Nhbi9TaGFwZSRLaW5kLmNsYXNz
dVNrTxNRED3b127XC63FIi8FEaFblKKID1qxpS5CLK1heWTjB7OUtZS0W7Pd8tmfpCURotHw2R9lnHuzRrS1STt7zp45d2bu9MfPL98B6HghIyBhqGnXrHbVcjLGkfXennlVdw6jkBBiCCMiIWjoBQnJUh9ZlusU
hijXKfuF7a23JObkFQbGych6ZVs3djg1yBDjVPjltq6XOXOVISEYo1zZNzlzjSEpmDW9UNzgzHWGEYxKkGf2CqVd3ZAw/KZvKSrGMSFjlOEGbpJDtdFybHJMaaVj68TKNCynlqkcHNtVj7RTuCVjmuE2ZqiyPwLd
6TTpsBOr0bEr7yQspy5lFxtWu529RBieW3dq2csncAPhP8swhxRNIFd36t4q1Z3qzdzU9hSEVepzVkFUAVMQU5BQkOTcfYYHWOK9i3raEkZSWv/u6ZzfmlCxdUiNx0p1xy53mge2u2MdNIjR+hSg/cctvmV7R63D
15ZrNW3Pdsk3atRrjuV1XLIKprQ9uvFcteE3N/fPCHJ9fVfJWTVaHbdqr9d5Sap4ucBzya5st72NVtuTQQs3+LeBBLbpOLYr7kC0yR3zizSmKVpmOT/KtxWgGPUj82PMjwk/JnmMj/G9osww6R9iiXyWCU1T5B+1
i+HPGLvA+EdCEh7Rb0S8o3uirXmMgK8PCFZNSOlzTF5A6tU/4afQ4weQmHYCQZE6STHIS0/PT5zhzqe+edEAlQrxfQqevxJX+VL45a4hJMpNxyPfIJnBLv1bzVAXsmGGuzRdM9LFgGHKXcQNU+liyOgtT0EWK75f
0/fb/UpuCS14hvQpggLMhwSQBbgbFkAV4F5EgAEBFmQB4gJkFAGGzrF4iuHeDkN+Uzk8E3EVz0XMU2M0U1JJ9FzMj/wCUEsDBBQAAAAIAAAAQQDNTSlo2wkAABwSAAAUAAAAbWVnYXNjYW4vU2hhcGUuY2xhc3Od
VmtwG9UV/la7q9VjEytO1oktKwnGSWTZsUOCBcTBhJgERPxII2Mw5qG1tbGUyJKQZCeB1i3FpDxaWvqEluIQAm4p0yE0DxfS0pnOtDO0f/u30z/9z4/+IUNIv7u7lh3HZDrVaHfvOfc7597znXMfn3750R8B7Mf7
AXgga1B0qPBKCB01p8yOnJkf7xgYPWqNVSR492Tz2Uq3BDnaMqTBJ2GNDZqsZHMdD5jlTJ9ZDECD7EcQuoZVOlajRsLqCWvcLI+Z+Y5kxixaErRMdjxjlemypnfRA627hOUaHbXCzJsrHCdIqNbpMIRKKU9OlIVi
vY4NqJcg0Udtb9X/oFUqmdk83YTRqCGiYyM2MZblABqKJyFcNQbQhFs1NOvYgq0S1l4/2+aD2XyaUy6U0tm8mbODT2iIStiwyFCfWRnL7D8xZhUr2UI+gG2ICRpbJcSivYuwZKWUzY93LdEMZkqF4+ZozupqGRKT
3q6jHR2cWkaCZySp3MvcBLATuzTcrqMTcbJ53bDEqaXCpJiiEj3Qkggwojt13IXd7Bizcrmy6EiIjj24W0O3jnuwdyFztpdEvmKNWyXGOGXmJq2BIxLqaNF7A6KrlrPZp6MH99G5WSzmTkroiPZeT1hXy5KcHpnM
jwlKOg64ja4gDuB+DQ/oSOBBCauuyz8LYqwwUZysWIkj946WrTzT27OUQacUu246QsuNeA0dtZCwT7DTr2MAh5jHCfMEw4gmEg5rh3UkHX02L+riIR1DeJjs3Zc4nKR6ZCSh3NOpPCvScVi8+oXVYzoexxNE5bJ5
VnYwOpIcSSb4axmq5YLap8EUmbQrbUxHGgT5Mxbrv5KcnBBdD4q8j+vIIMvpjGYLE5ZQ23M9piMHgcoyjQ3LmbZLs4tDPSqSW9BRFPXry+YrQyKRwkFJRxkkUS3nsmn69YpwRxhOgFHt7xlMDPRTWNVTyJcrpmsn
M8tc2/5kdjxvViZLNNt6/TLds0JtjCS7uyRElwNXmvFIQkCN6I3rtmWITPYUxExreklo/+TEqFUaFAuEs0xWzLFj9OrKXodGsQA4ESoU87h50omRORVBZ0wx+68m7gCL3pyySqYwt0uBmtU5c2I0bTbb1s07JNSv
bN8ywjF0F8yiEdD10RWosQmvAs0TAujbM5Zzd9NAsjBZGrMOZEVQAXuAduGE1dTP/a/PEhww/6F9hUKlXCmZxT6rkimkyyH8kKlZYXmssAJqVPxYFMRPdLyMl0J4iYrXhOJ1HS/a0i+E9IaO7+CFEF6o8WI2gNN4
S8MZHW/jrISmRafZ/FThmNXRa4fE2ZhHzLFKoUTygxNLpb8vnZxr5Ez+ATOfzlnl5t5C4dhkseumm+R1hoMnucX8X53OkDe3bbmxt8fM5ZLZisWS1RP5vFXqyZnlsiX2VVEGGn4lYcv/FKWG9yRsvDmU5euAsYPp
8IiliAaxEbG1AZPYxG1sim0PjiMkzkC2Q+KU47dWHLfsP2H3n6Rcu0w2lshP8+F2ZNuDh9Uz7Pk6W09CtsfdFbsEKfYxtOFL8F9AYLEZWmyujbVeQF2s9TwaLmDzOZpJ+AbfDfDyvRYKB2zgAFuwDjEOvxN1DIh7
mjOYNEwE9xvJG7uIW96D/Ys6H04JxAPdfA7zeYnPeT6ffYxtw5J0CS2fNL4BTZnDp/Ic/hIOtbyFVeFQ69u27iJ1H4ZDvrfgD4dCZ7EtHDJmcUs4tN7W1J+FEQ5tnEVNOLRpVmi2nLbtpmn3dFiZxeawOovwgoea
swIZsZEbHeQgkYfC3lnsDGuz2M5RZsUom2x801lhu21WjLLDHuU223aXY7uBtuvCoehSnSK/bydG8NdElsDkxsnePp4PQ2jEK4hgnqn+D680KvumbURdm1+Ta+TgmjWybARlObxeloMyT3jgm9jt5rSJbkVOA7Hz
qDuPtnDn+9VUeSGwzbxm3FXF30K00PobTtXuyM/jtuVwkSOeoi78duZQnBqNdB9onMcd8+iKfQReXn6P/TL+hIM3DtjGJ7mih9Cih96bedjB51tVD1udSsLqWLjxIvrs99fSy206+TyLb7s2n7DGBM+5DzHYGNKm
d+5WIiLgRmVaOQ1f7SNMin70TlXmrDYr6bD45OoVpf3UevUoWUnNY3gej8a9SwHFekVeDtAMr+jKGFpqMcd1doXvJvFdXL57sBd3w2S1i7xugeca065qCEqSpCEFiQosVXg8Iqc83d1g3uHNWyw6S4xkj3bZ37+k
vVuR46qhCukMNsXcStjuaDKK4GtkRpXmrv1zCW5DbHu94giLgH/XKx9Uo6gl7+CVsB73MeH7Mcr73bQdnfKluIMf5F+6guYv4OEnQivel9zV38gJ68TOCv+XA7s1Oe6T4345HjBEpW421NQZzDjtM+hujRgBQ8mk
Og1vJh40/IbvLDa1Ruo1w6+k2xd6jODb8M/4r81d+5fomfFLRmCAhmqaNsE34J1DKzt87UaQujPE+hjTZ20RynRh+/M53oZmAuyaOlcNNo5VfD/IojnIvbaX4fSx8PpZvgPcoQ8xfYd5j0vyIjaI5/AQXiPmTfYI
Qjrgu4Y1CGrib7PiJJJv4As0SU1X4P8Cq6XaK1h3xa6N5zDjJvdvZDnI7xypWNvKlfFkdWWkWLRcMHFVbrTrk0HZNSmEBU1KEZUY1xxI0YX4qpBiFeK3KzkVDzDtmhHIGP5UO5tet5leUPucttdtp05R7U2LnKQz
p/K/rS47pzxGuPWnWdoWsjhC+XmcckvAYgn4+VWdcbv5Gf0rcrFIJHM5eAGjclwxFCf/D/vvUGUuJc0R99Wpbg07ALG4Op837xDaUUNRUhGhUVKO6Aoddap5aEZjVj+eUfh+V+w1cUV2lrah2Lw45e5qXF68DqTo
QrQqpFiF+OyRvBFBSIfdVp22Ve3QFgTVEcwXyaCaNnyGtkDb0kI7xiWdY6FNYD3yuBUFFluRZ+JTLMESe4ts5XkRmOJF7Tj+zIN92qH8Khok6SpWK9LnuJ+1FPKIa51bS/8g5WKjOOVQ7rwzlwN9cnfEoXaCrItN
wCX+kVaH6CMRh2cltctlvqronMfR1+Hl9tAWqbq0mXEwC1I7C23AZv6dGZnvV9sWdxLnzHuMt4XHeeo9gRYW+UPc6E6wPU3dDPcWEZ8B9Spqxcq5ilWSdPvniDoh8h5bPe9k97xrvYi85yKe+mD54UH8y1+BV1bA
t3Fy37XbAv8jJkb8ngn5/oDUsKxeDgzLysCwIg8kh5WqpFBSbUl2Ja8teVxJq0rCzleVPJRC3qqhLWpVrxR/h8FzyyYY4EL7ns3lK/g+vwq1TfgBW5sZ3Jt8XuW0f+q2flZt/Ry/5NEhqsZDfBDv7t2AOfwav0H9
fwFQSwMEFAAAAAgAAABBAKfKSKunAAAA2wAAAB8AAABtZWdhc2Nhbi9UZXJyYWluJFByb2dyZXNzLmNsYXNzXU4xDoJAEJxDEEQ0tvYW2sgjjEYaNdHYn2RDIHgkt6ePs/ABPsq4EG3cYic7mZ2Z1/vxBLDGOISn
ML1SoTnXJj2Rtbo0s4NtCkvMIXyFSaXvOq21KdL9paLcKfiurEkhmGfZ4qwQH5ubzWnTkcnXZNm+KUQ7Yrdt2IUYitd/lOgzY8iuas1MLPpfdh9Q6KEdJS0CCCF3KNtDhEGHMRLBWJTSAqN+9AFQSwMEFAAAAAgA
AABBAD2IoIoSCwAAvRUAABYAAABtZWdhc2Nhbi9UZXJyYWluLmNsYXNztVcJfFTFGf9P9nibzUuyBB6wkIAi0iQcS7GsmgByJbA0B2VjMMRKXnZfsgubfevu20CwB7XY1trWUmtrtSdUsZcFK0kAQUtPrW3tfVpb
29ra015etaT/eZuEJG4U+7O/ZN/MfPOf+c755psHzxw/BaBOTPeiAA4FThUuuAV8O/RePZDQk92B5s4dRsQScK+IJ+PWKgFHZVVrITwoVOBVUQSV8B6jW89E9GSgxUin9XhSoGD3UgERksASFaUSVbBnqRxOUVEm
hyIpR9NUaJjOUYyA9rAkzVThxywBV2fc7DEkea2C8nFCha10PNntwRwBNZJNp42kFY7oCcOD8wRKY2Y6vsdMWnrCJiqYJ3BZxOwJdMetWLYzsFtPRo10t5kJWDlxo/GurmwmbiZ7IoFdZjoRDWyVX3t1o57Uu420
F/NxoYIFKl6FSvI4K8u6hJ7JULpuw1pvRBJ62ojWx41EVGBxZcNEkWurxpDSRleCtg3Y8FovqrFQwSIVi7FEYMYkOIHijGGtiUSMTCbemaB9nJXbqlrl6qUqXo1ldBUBoSR9Nn2sADlH1oYk9jVYriCo4mLJac25
msb2R++ywFrZ2mrHu+JGupUsvWRZl9QpT1TBpQIrznVPM2IwbJrld4Nhdqf1VKzPi0tQq2IFVjLauLFU0Rb7MqxWsEbOrBVY9fI8mhPa7EmlpeFMhqirclt9VasH6xlEIwG8JBpPe1DPeFzixUaEFGxS8Vo0jI++
voxl9AgU0eWb02bKSFt9Apfk8faL+3+Y5EETNezRU5kyHsbNKl6HLfR/j76T8iYjurWVSrKXsfSkxUibWRnaFArl2agILbhcQauKrbhCoMwGJONmoCueMAKbdUueMbNLoDaPqO2TyjpuB5vJNhXtuFKgUBpAl6dP
xlpeuIKrBC4cP6Fb3L8zaxmM6ISxZmTkRQd0BZ0qImCYTx2/SEKp/JRI2tAtY308zWDmOZe0LZX5OLc3nBPXybXsUtEttZRulkua9B7KOBtxFTuwU0Dp1RNZo5n2XJDnnOXxTxkEeqR7kxOWTB4bUo6UiquRFihh
5JqJXiPMY885gcrJ95joBDpopj1B+nrd0puzViprcY2h9yjoFSgfmV2b7eoymMPGI3YLzLERWSueCOyJpwIbtoU2j8fsGeExyrw5ZSSbUxZPm/TtG1S8EW9i7kwau8auFNhwTg48u9uIlpwZuxFT6C7slVfYWwT8
lfkxMo9ksdeLTO5znYq3yUTj2ZWOWwbTpiS+Q8X1kui1iWFeKDb5BhXvwruZOWyyzCDta+V+Gdyo4r3y4nRFEmaGN877RuLX9k1LLG3uksnRi/14v4qb8QGmcT0aDWdTdj4yovJYN+RZQXkV3PICy64zU305WxTi
Vtym4MMqPoKPCpw3Hhdmzojq6ehZPDPZlrrNDWvW1W2vuyIUbgk1bRCY1/BSy2qlBz+u4hM4IJOV2Uv12/K67VxcOWbfSQL2kyM34HDAhpJjIu0OgdkT43Uc4E6BiheG6xiI1ObTKj6Dz/JcMR7HTAnU/+/hOGYf
WuwQ7pLR+Pmzzp0AkcFzO+7y4mDu8wUV9+AoUwtno/YVzmor5GVRNCA3GuTdXhkK2XfhQRxXcQL3MgtLsB2jNjws506puE9Gqj1Xn00k+iT1Ri9O40sKvqziK/iqQN25XqGpeMpgzjECDSZrouEij1dfb5xrGA+y
NJS39CYp2Wl8XcUDeDCXOUP2vRVhuIR4Q7wiDGslj4dUfBPfove6DCsS22jEu2MW71CBdmmh0CvEav7oxjIIawvxML6j4LsqvofvC4T/Dzzos9hZZRzt7fTnD/EjBT9W8RP8VGDly6t7cpuzfOhlmSKdNTOS67eY
jZQokta7rBxGOjBcFZI6/lzFI1JBj13yhaKZIjyKXyr4lYrH8Gsm14kF/3wq0y0zGTfhkbNzYy5OT+O3Kh6XudEbSRh6ep0eicmidV1dA6uq4pG6plXepQ7WPx7OtYQa6tgvgMSZUcJLGyhrU7an00i36HbV62Jh
mKWFipmrIjsb9ZRNV/A3Zt48tQzZ1+2OGPZ5zSj457j8PDpDfl229LPG1ljj8wAxGV2mvxl504TM19MV/HuEgTzxzWMZyBMpUJ13sWQ50bSSYcKUay6qpEyhFwBGbV+bd7E3bGbTEaPe1ksdpi+RzHlAm4yM1WhI
s8onzFrTtDIWa/BGw4qZ0YxHuEjNyGeQ2G7/LWFUeoTCPCSWpPS0VeoWhV7hFUWKUFnZiGKB+WftGk/2mjuNYRfkatl6XZZtLJdvGXvdDQNzbDcyqFnrzW8wzZ3ZVJ4aerKFLX0pIw+8/cWLs+Et1umJRJi3Oi2m
hpJJI20/cGR5WTzhfHpG7K2IspHa9qW0UMS0kQpqUiiNmgNjKRN+Ac+Cgpn4HVQeg99DHocnOP7DmPEf4ZMPcPZ98oltt2XDLV/VdsunNFs30bw/uPJPHLXCASfbBdUDENWzj0KpLj+K4uqKo/BVV1TE7i08iql2
x3MUM44QKfBnfudQImAu156HQpyPEszDVFyAcvk45p8Hf8FKcpI8biLKzXaj6yRmtznKKsJtzrK54YaFp1Y6VlWUH8D8hRXLapxl5/ud/bigxuV3sa3yu8SsfgT2OcShoUecg7iIvxqHOohVR2yNpRQLyBuoojTV
fIwv5HN5ER+0VajBEqxCAGtpvw18Cf+VqGIUnME0BU8K8QwF/DtJTirzD4r6Lzw1bI5LuaGL7fll68rqBrFhWOJGSjxrboXmPI5mIDyI8OFRS7jZAsv5exrP5DQWQW7qIeWOhcfQxtR9Eq8fxPatCznkyRtE7DgS
wDGYBWg8gUzbCWT529W2iMi+QVwzgDcP4NoBvLVpcfU98PVjH5upNU6/81TQ5Qi6NbfmOoDpfqfmXh5UFmtKP96+z01DPSHxM/rxzsX9eM8hzKxx5joqrer0u/pxk99536KFzpP4YJvjbnyIqnxs6xFKvQZ92MuS
9FqWwNezzdm3Gl7bKCW06AWoJWoFQvTr1bRuH9/ge0m7GatZuKyxbbwK7iG+OBUFHgUt9j8z7LOCFnoG/iYF+4doF9f46f0Q/HieJc8RpzxH1PP4z3D8PM2RjJ/eEzhIM93O36G26pypPjWAzw3g8ACONJ2Ap212
OfW9ewD9NU5H0KVRadrt1AFodkdzcfZY6z4XLfX4YkmiqU76nTWSfr/fddg21/0TzEUp5mAbdAoa4TNwx6h15tk+Xs/ZOkZePRoZa63YSGwIV7HVOSetcjFcZ7BUwUHqLZ5D+RBPipPaC+p90FZ+2Co5yqhFxpnj
DIZyMSoeoDHK2JbNGcQXpdLlDEyfJyG1dmvOKQVIBBXf6qDHESzUCjVFU2IH8JjsJYJezetK3YoiOUodQrGmOKN2PxosqtC8XBvrCKrlWlGuVzyIr2mqVqypHHdoxfLbj2/UlDiCpVqp5jkAyxH0aT7Zi2pezRPT
Sjv8boZsTCviqEPzdQSnSMJUbYq/5B58Wyv1eWJKxzLNZ7fLB/ED32XRm1olZkYO87OJmP0t+3z02G37Svm9we/SCp0dtlrH8AsH9hWSOmsQv/G7D48mhk3SQnxeO7EF0xBmkmqhiy7n6W2lE7fiGlyB69CGG+ms
O9GOh3Al02kbniT9KWwXbvpChS5K0Wm78HJ4hngCCp1CuuhR6UgZ1M9jrgiJIWaZ0nEzwh48bCMK6fLu5+AaYh72jEVJ58oPCkgsGHb1o0JWPiWkeSCE0/66RQlps5ipH8ZpiuRnBeYRPrdHTBFThQb/fwFQSwME
FAAAAAgAAABBAOw5C2YMAgAAwgMAADEAAABuZXQvZmFicmljbWMvbG9hZGVyL2FwaS9GYWJyaWNMb2FkZXIkRm9sZGVyLmNsYXNzlVLbbtNAED0bJ7HrmCY1tDSFFkIDJIXGFHhASoWEQkKRolIRhFTxtHY2YStf
KttB6l+BeGgBwQfwUYixE1VJLxJY65nds3PmtvP7z/dfANp4qiMDRUXWQA55htIB/8Qtl/tD6419IJyYIb8tfRk/Z1Bq9fcaNIaiJ4Y8crjf8IK+cCMNOoNxCvZlqMFgYA0d8yiqKBlYgDnjvHcUxcJjKAxFvBcG
hyKMjxie1bpTJnEo/WHzPFI/D6m4Nus+hQtYwnUVywbKWGEw03tfBtZAusLa4/FHhkwwYGheEPfDpYFnPDSTIDcNrGKNYT4OXthR4I5iMfa+VLuQo+E29dUJ/IEcqrjD8MAXsTXgdigdz7HcgPdFaPFDaXVSrJsC
1U7gktJRgTJH4q6Be7jPkN1pv20zbHb/wwl1rM5Q/RcGBWjRM9Ozd6UvdkeeLcJ33HYJ0en1XnFPvJRkZdChlZaUHrVtx50Mjt4LRqEjOjLhLEz7biTNIdtdEcU7QUTTZrz2fRG2XB5FIqImjdPFFtWbAUON/uWk
bJreLO1paElu0GmVNCOd2zgG+0Ib6irJfAoWST7E2sR0C0qKlk3VnDMLJ7hCS/mJqydY/IYbDJ/P0BdJbk7RcxP6mJwl5r5i3updRl+BhsZpoutUSPIVfqCyf4z1r6ieTbdECVqkM3hE0RJdw2PSOt1WaP8E5b9Q
SwMEFAAAAAgAAABBAHVcM98mAQAA9AEAACoAAABuZXQvZmFicmljbWMvbG9hZGVyL2FwaS9GYWJyaWNMb2FkZXIuY2xhc3OVUEtOw0AMfdOGpk0DlF8REssuihDMAbosDVQKBQEXmKROmCqZoCTlXIglCw7AoRCe
sGFZZuFne/z8bH99f3wCmOG4hxbaLhwfW+gInBuqZaKiUsd5LLNCLamU6kXLoMmFTWIUFBmDgHMze5gJXIT/YE1cdAVGmzBceAKDlXpVMlMmlXfRiuJaoJ9SPTdVrUxMAuPx2Ub6E553WiyZsRtqQ4t1HlH5pKKM
Mx53vFY5XWneasgNG1GjC5nojOS9qp+Z7nPVtDCJTps677FYlzEF2nbY+yt1aek854Kq+pasTsXsuTFUTjNVVcRh5/ccfHMXPdjXZuzDh8A2R6eM9jnvEG+MAjtsO0226/ASGPAnC1tk7j7bFg5waDlc1cIRe17j
uRji5AdQSwECFAMUAAAACAAAAEEAun7GURMAAAARAAAANAAAAAAAAAAAAAAAgAEAAAAATUVUQS1JTkYvc2VydmljZXMvb3JnLnNsZjRqLnNwaS5TTEY0SlNlcnZpY2VQcm92aWRlclBLAQIUAxQAAAAIAAAAQQAs
cRYyVQIAAM8EAAAaAAAAAAAAAAAAAACAAWUAAABtZWdhc2Nhbi9Mb2dGaWxlJExvZy5jbGFzc1BLAQIUAxQAAAAIAAAAQQA5rj/3QQYAAHkNAAAWAAAAAAAAAAAAAACAAfICAABtZWdhc2Nhbi9Mb2dGaWxlLmNs
YXNzUEsBAhQDFAAAAAgAAABBAO2FpenpAgAAHQYAABoAAAAAAAAAAAAAAIABZwkAAG1lZ2FzY2FuL1JlcG9ydCRTcG90LmNsYXNzUEsBAhQDFAAAAAgAAABBAKZvK85+AQAAUwIAABsAAAAAAAAAAAAAAIABiAwA
AG1lZ2FzY2FuL1JlcG9ydCRUYWxseS5jbGFzc1BLAQIUAxQAAAAIAAAAQQBP6Et3ux4AAAc9AAAVAAAAAAAAAAAAAACAAT8OAABtZWdhc2Nhbi9SZXBvcnQuY2xhc3NQSwECFAMUAAAACAAAAEEA+OaFDowDAAA3
CAAAGQAAAAAAAAAAAAAAgAEtLQAAbWVnYXNjYW4vUnVsZXMkUnVsZS5jbGFzc1BLAQIUAxQAAAAIAAAAQQB01lE/rAAAANwAAAAZAAAAAAAAAAAAAACAAfAwAABtZWdhc2Nhbi9SdWxlcyRUZXN0LmNsYXNzUEsB
AhQDFAAAAAgAAABBAAo4JZGhDQAApCUAABQAAAAAAAAAAAAAAIAB0zEAAG1lZ2FzY2FuL1J1bGVzLmNsYXNzUEsBAhQDFAAAAAgAAABBAH7wekyZAgAAUQUAABoAAAAAAAAAAAAAAIABpj8AAG1lZ2FzY2FuL1Nj
YW4kU3F1YXJlLmNsYXNzUEsBAhQDFAAAAAgAAABBAO3P2wdZDAAA5RYAABMAAAAAAAAAAAAAAIABd0IAAG1lZ2FzY2FuL1NjYW4uY2xhc3NQSwECFAMUAAAACAAAAEEAz80xWZ0CAACzBAAAGQAAAAAAAAAAAAAA
gAEBTwAAbWVnYXNjYW4vU2hhcGUkS2luZC5jbGFzc1BLAQIUAxQAAAAIAAAAQQDNTSlo2wkAABwSAAAUAAAAAAAAAAAAAACAAdVRAABtZWdhc2Nhbi9TaGFwZS5jbGFzc1BLAQIUAxQAAAAIAAAAQQCnykirpwAA
ANsAAAAfAAAAAAAAAAAAAACAAeJbAABtZWdhc2Nhbi9UZXJyYWluJFByb2dyZXNzLmNsYXNzUEsBAhQDFAAAAAgAAABBAD2IoIoSCwAAvRUAABYAAAAAAAAAAAAAAIABxlwAAG1lZ2FzY2FuL1RlcnJhaW4uY2xh
c3NQSwECFAMUAAAACAAAAEEA7DkLZgwCAADCAwAAMQAAAAAAAAAAAAAAgAEMaAAAbmV0L2ZhYnJpY21jL2xvYWRlci9hcGkvRmFicmljTG9hZGVyJEZvbGRlci5jbGFzc1BLAQIUAxQAAAAIAAAAQQB1XDPfJgEA
APQBAAAqAAAAAAAAAAAAAACAAWdqAABuZXQvZmFicmljbWMvbG9hZGVyL2FwaS9GYWJyaWNMb2FkZXIuY2xhc3NQSwUGAAAAABEAEQDsBAAA1WsAAAAA
'@

try { Main; $code = 0 } catch {
    $code = 1
    Write-Host ''
    $text = "$_"
    if ($text -like 'STOP:*') { Write-Host $text.Substring(5) -ForegroundColor Red }
    else { Write-Host "Something went wrong: $text" -ForegroundColor Red; Write-Host $_.ScriptStackTrace -ForegroundColor DarkGray }
}
exit $code
