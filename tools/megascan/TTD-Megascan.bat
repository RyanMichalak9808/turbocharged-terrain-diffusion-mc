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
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
EQARAOwEAABMbwAAAAA=
'@

try { Main; $code = 0 } catch {
    $code = 1
    Write-Host ''
    $text = "$_"
    if ($text -like 'STOP:*') { Write-Host $text.Substring(5) -ForegroundColor Red }
    else { Write-Host "Something went wrong: $text" -ForegroundColor Red; Write-Host $_.ScriptStackTrace -ForegroundColor DarkGray }
}
exit $code
