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
ABEA7AQAAEtvAAAAAA==
'@

try { Main; $code = 0 } catch {
    $code = 1
    Write-Host ''
    $text = "$_"
    if ($text -like 'STOP:*') { Write-Host $text.Substring(5) -ForegroundColor Red }
    else { Write-Host "Something went wrong: $text" -ForegroundColor Red; Write-Host $_.ScriptStackTrace -ForegroundColor DarkGray }
}
exit $code
