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
@@JAR@@
'@

try { Main; $code = 0 } catch {
    $code = 1
    Write-Host ''
    $text = "$_"
    if ($text -like 'STOP:*') { Write-Host $text.Substring(5) -ForegroundColor Red }
    else { Write-Host "Something went wrong: $text" -ForegroundColor Red; Write-Host $_.ScriptStackTrace -ForegroundColor DarkGray }
}
exit $code
