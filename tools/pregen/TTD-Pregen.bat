<# : TTD Pregen. Double-click this file. It sets up a small Minecraft server and pregenerates a Terrain Diffusion world.
@echo off
setlocal
title TTD Pregen
set "TTD_SELF=%~f0"
set "TTD_PS1=%TEMP%\ttd-pregen-%RANDOM%%RANDOM%.ps1"
copy /y "%~f0" "%TTD_PS1%" >nul || (echo Could not write to the temp folder. & pause & exit /b 1)
powershell -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%TTD_PS1%"
set "TTD_CODE=%ERRORLEVEL%"
del "%TTD_PS1%" >nul 2>nul
if not defined TTD_NOPAUSE pause
exit /b %TTD_CODE%
#>
# Everything below is PowerShell (works with the Windows PowerShell 5.1 that ships with Windows 10 and 11).
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12
Add-Type -AssemblyName System.IO.Compression.FileSystem
$OnWindows = [IO.Path]::DirectorySeparatorChar -eq '\'
$TtdRepo = 'RyanMichalak9808/terrain-diffusion-mc'
$VsRepo = 'RyanMichalak9808/td-vanilla-structures'
$Build = if ($env:TTD_PREGEN_BUILD) { $env:TTD_PREGEN_BUILD } else { 'cuda' }
$Curl = if ($OnWindows) { 'curl.exe' } else { 'curl' }
$Headers = @{ 'User-Agent' = 'ttd-pregen' }

# ---------- talking to the user ----------
function Say($text, $color = 'Gray') { Write-Host $text -ForegroundColor $color }
function Step($text) { Write-Host ''; Write-Host "== $text" -ForegroundColor Cyan }
function Warn($text) { Write-Host "NOTE: $text" -ForegroundColor Yellow }
function Fail($text) { throw "STOP:$text" }
function Ask($question, $default = '') {
    $hint = if ($default -ne '') { " [$default]" } else { '' }
    $answer = Read-Host "$question$hint"
    if ($null -eq $answer) { Fail 'No answer was given.' }
    $answer = $answer.Trim()
    if ($answer -eq '') { return $default }
    return $answer
}
function AskYes($question, $default = $true) {
    while ($true) {
        $a = Ask "$question (y/n)" $(if ($default) { 'y' } else { 'n' })
        if ($a -match '^(y|yes)$') { return $true }
        if ($a -match '^(n|no)$') { return $false }
        Say 'Please type y or n.'
    }
}
function AskInt($question, $default, $min, $max) {
    while ($true) {
        $n = 0
        if ([int]::TryParse((Ask $question "$default"), [ref]$n) -and $n -ge $min -and $n -le $max) { return $n }
        Say "Please type a whole number from $min to $max."
    }
}
function PickFolder($title, $start = '') {
    if ($OnWindows -and -not $env:TTD_NOPAUSE) {
        try {
            Add-Type -AssemblyName System.Windows.Forms
            $dialog = New-Object System.Windows.Forms.FolderBrowserDialog
            $dialog.Description = $title
            $dialog.ShowNewFolderButton = $true
            if ($start -and (Test-Path -LiteralPath $start)) { $dialog.SelectedPath = $start }
            $owner = New-Object System.Windows.Forms.Form
            $owner.TopMost = $true
            Say "$title (a window has opened)"
            $result = $dialog.ShowDialog($owner)
            $owner.Dispose()
            if ($result -eq [System.Windows.Forms.DialogResult]::OK) { return $dialog.SelectedPath }
            Fail 'No folder was chosen.'
        } catch { if ("$_" -like 'STOP:*') { throw } }
    }
    $typed = (Ask "$title - type or paste the folder path").Trim('"')
    if (-not $typed) { Fail 'No folder was chosen.' }
    return $typed
}

# ---------- files ----------
function MakeDir($path) { [void][IO.Directory]::CreateDirectory($path) }
function WriteText($path, $text) { [IO.File]::WriteAllText($path, $text, (New-Object Text.UTF8Encoding($false))) }
function Sha256($path) { return (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash.ToLower() }
function GitSha($path) {
    # The id GitHub gives to a file: SHA-1 of a short header and the content.
    $bytes = [IO.File]::ReadAllBytes($path)
    $header = [Text.Encoding]::ASCII.GetBytes("blob $($bytes.Length)`0")
    $sha = [Security.Cryptography.SHA1]::Create()
    [void]$sha.TransformBlock($header, 0, $header.Length, $null, 0)
    [void]$sha.TransformFinalBlock($bytes, 0, $bytes.Length)
    return ([BitConverter]::ToString($sha.Hash) -replace '-', '').ToLower()
}
function Download($url, $target) {
    & $Curl -L --fail --retry 4 --retry-delay 3 --progress-bar -o $target $url
    if ($LASTEXITCODE -ne 0) { Fail "The download failed: $url`nCheck your internet connection and run this again." }
}
function GetJson($url) { return Invoke-RestMethod -Uri $url -Headers $Headers -UseBasicParsing -TimeoutSec 60 }
function RepoFiles($repo, $path) {
    $url = "https://api.github.com/repos/$repo/contents/" + (($path -split '/' | ForEach-Object { [Uri]::EscapeDataString($_) }) -join '/')
    return @(GetJson $url | ForEach-Object { $_ })
}
function RawUrl($repo, $path) {
    return "https://raw.githubusercontent.com/$repo/HEAD/" + (($path -split '/' | ForEach-Object { [Uri]::EscapeDataString($_) }) -join '/')
}
function FolderStats($path) {
    $files = @(Get-ChildItem -LiteralPath $path -Recurse -File -Force | Where-Object { $_.Name -ne 'session.lock' })
    $sum = 0L
    foreach ($f in $files) { $sum += $f.Length }
    return @{ Count = $files.Count; Bytes = $sum }
}
function CopyWorld($from, $to) {
    # Copies into a folder that must not exist yet, then checks that every file arrived.
    if (Test-Path -LiteralPath $to) { Fail "This folder already exists, so nothing was copied: $to" }
    $before = FolderStats $from
    $free = (New-Object IO.DriveInfo([IO.Path]::GetPathRoot([IO.Path]::GetFullPath($to)))).AvailableFreeSpace
    if ($OnWindows -and $free -lt $before.Bytes + 1GB) {
        Fail ("Not enough free space to copy the world: it needs {0:N1} GB and only {1:N1} GB is free. Free some space and run this again." -f ($before.Bytes / 1GB), ($free / 1GB))
    }
    Say ("Copying {0:N0} files ({1:N0} MB)..." -f $before.Count, ($before.Bytes / 1MB))
    MakeDir (Split-Path -Parent $to)
    Copy-Item -LiteralPath $from -Destination $to -Recurse -Force
    $lock = Join-Path $to 'session.lock'
    if (Test-Path -LiteralPath $lock) { Remove-Item -LiteralPath $lock -Force }
    $after = FolderStats $to
    if ($after.Count -ne $before.Count -or $after.Bytes -ne $before.Bytes) { Fail "The copy of the world is not complete: $to`nThe original was not changed." }
}
function WorldInUse($world) {
    $lock = Join-Path $world 'session.lock'
    if (-not (Test-Path -LiteralPath $lock)) { return $false }
    try { ([IO.File]::Open($lock, 'Open', 'ReadWrite', 'None')).Dispose(); return $false } catch { return $true }
}
function WaitUntilClosed($world) {
    while (WorldInUse $world) { [void](Ask "'$(Split-Path -Leaf $world)' is open in Minecraft. Close Minecraft, then press Enter") }
}
function FreeName($folder, $name) {
    $try = $name; $i = 2
    while (Test-Path -LiteralPath (Join-Path $folder $try)) { $try = "$name ($i)"; $i++ }
    return $try
}

# level.dat is a gzipped binary file; these only touch what is needed.
function ReadNbt($path) {
    $in = [IO.File]::OpenRead($path)
    try {
        $gz = New-Object IO.Compression.GZipStream($in, [IO.Compression.CompressionMode]::Decompress)
        $out = New-Object IO.MemoryStream
        $gz.CopyTo($out)
        return , $out.ToArray()
    } finally { $in.Dispose() }
}
$Latin = [Text.Encoding]::GetEncoding(28591)
function NbtFind($bytes, $type, $name) {
    # Returns the position of the value of the first tag with this type and name, or -1.
    $needle = [string][char]$type + [char]0 + [char]$name.Length + $name
    $at = $Latin.GetString($bytes).IndexOf($needle, [StringComparison]::Ordinal)
    if ($at -lt 0) { return -1 }
    return $at + $needle.Length
}
function WorldVersion($world) {
    try {
        $bytes = ReadNbt (Join-Path $world 'level.dat')
        $text = $Latin.GetString($bytes)
        $at = $text.IndexOf([string][char]10 + [char]0 + [char]7 + 'Version', [StringComparison]::Ordinal)
        if ($at -lt 0) { return '' }
        $name = [string][char]8 + [char]0 + [char]4 + 'Name' + [char]0
        $at = $text.IndexOf($name, $at, [StringComparison]::Ordinal) + $name.Length
        return $text.Substring($at + 1, [int]$text[$at])
    } catch { return '' }
}
function AllowCheats($world) {
    $path = Join-Path $world 'level.dat'
    $bytes = ReadNbt $path
    $at = NbtFind $bytes 1 'allowCommands'
    if ($at -lt 0) { Warn 'Cheats could not be switched on in this world.'; return }
    $bytes[$at] = 1
    $out = New-Object IO.MemoryStream
    $gz = New-Object IO.Compression.GZipStream($out, [IO.Compression.CompressionMode]::Compress, $true)
    $gz.Write($bytes, 0, $bytes.Length)
    $gz.Dispose()
    [IO.File]::WriteAllBytes($path, $out.ToArray())
}

# ---------- mods ----------
function ModId($jar) {
    try {
        $zip = [IO.Compression.ZipFile]::OpenRead($jar)
        try {
            $entry = $zip.GetEntry('fabric.mod.json')
            if (-not $entry) { return '' }
            $reader = New-Object IO.StreamReader($entry.Open())
            $text = $reader.ReadToEnd(); $reader.Dispose()
            try { return ($text | ConvertFrom-Json).id } catch { }
            if ($text -match '"id"\s*:\s*"([^"]+)"') { return $Matches[1] }
            return ''
        } finally { $zip.Dispose() }
    } catch { return '' }
}
function ModList($folder) {
    if (-not (Test-Path -LiteralPath $folder)) { return @() }
    return @(Get-ChildItem -LiteralPath $folder -Filter '*.jar' -File | ForEach-Object { [pscustomobject]@{ Id = (ModId $_.FullName); File = $_ } })
}
function TtdVersion($modsFolder) {
    foreach ($m in (ModList $modsFolder)) {
        if ($m.Id -eq 'terrain-diffusion-mc' -and $m.File.Name -match 'mc-(\d+(\.\d+)+)') { return $Matches[1] }
    }
    return ''
}

# ---------- paths and settings ----------
function UseRoot($root) {
    $script:Root = [IO.Path]::GetFullPath($root)
    $script:Server = Join-Path $Root 'server'
    $script:Mods = Join-Path $Server 'mods'
    $script:Config = Join-Path $Server 'config'
    $script:SettingsFile = Join-Path $Root 'pregen-settings.json'
    $script:JobFile = Join-Path $Root 'pregen-job.json'
}
function LoadJson($path) {
    if (-not (Test-Path -LiteralPath $path)) { return $null }
    try { return [IO.File]::ReadAllText($path) | ConvertFrom-Json } catch { return $null }
}
function SaveJson($path, $object) {
    WriteText "$path.new" ($object | ConvertTo-Json)
    Move-Item -LiteralPath "$path.new" -Destination $path -Force
}
function ChooseRoot {
    $self = $env:TTD_SELF
    if ($self) {
        $here = Split-Path -Parent $self
        if (Test-Path -LiteralPath (Join-Path $here 'pregen-settings.json')) { UseRoot $here; return }
    }
    $memo = Join-Path ([Environment]::GetFolderPath('LocalApplicationData')) 'ttd-pregen-folder.txt'
    if (Test-Path -LiteralPath $memo) {
        $last = [IO.File]::ReadAllText($memo).Trim()
        if ($last -and (Test-Path -LiteralPath (Join-Path $last 'pregen-settings.json')) -and (AskYes "Use the setup in $last ?")) {
            UseRoot $last
            if ($self) { Copy-Item -LiteralPath $self -Destination (Join-Path $Root 'TTD-Pregen.bat') -Force }
            return
        }
    }
    Step 'Where should everything go?'
    Say 'Pick a folder on a drive with at least 20 GB free. Big worlds need more.'
    $picked = PickFolder 'Choose the folder for the pregeneration server'
    if (-not (Test-Path -LiteralPath $picked)) { MakeDir $picked }
    # A folder that already holds other things is left alone: the setup goes in its own subfolder.
    $isOurs = Test-Path -LiteralPath (Join-Path $picked 'pregen-settings.json')
    if (-not $isOurs -and @(Get-ChildItem -LiteralPath $picked -Force).Count -gt 0) { $picked = Join-Path $picked 'TTD Pregen' }
    UseRoot $picked
    MakeDir $Root
    if (-not (Test-Path -LiteralPath $SettingsFile)) { SaveJson $SettingsFile ([pscustomobject]@{ minecraft = ''; saves = ''; eula = $false; ttd = ''; vast = '' }) }
    MakeDir (Split-Path -Parent $memo)
    WriteText $memo $Root
    if ($self) { Copy-Item -LiteralPath $self -Destination (Join-Path $Root 'TTD-Pregen.bat') -Force }
    Say "Everything goes in: $Root" 'Green'
}
function ChooseGame {
    Step 'Your Minecraft game'
    $guess = if ($env:APPDATA) { Join-Path $env:APPDATA '.minecraft' } else { '' }
    $game = ''
    if ($guess -and (Test-Path -LiteralPath (Join-Path $guess 'saves')) -and (AskYes "Put finished worlds in $guess\saves ?")) { $game = $guess }
    while (-not $game) {
        $p = PickFolder 'Choose your Minecraft folder (the one that has the saves folder in it)' $guess
        if ((Split-Path -Leaf $p) -eq 'saves') { $p = Split-Path -Parent $p }
        foreach ($c in @($p, (Join-Path $p '.minecraft'), (Join-Path $p 'minecraft'))) {
            if (-not $game -and (Test-Path -LiteralPath (Join-Path $c 'saves'))) { $game = $c }
        }
        if (-not $game) { Warn "There is no 'saves' folder in $p." }
    }
    $Settings.saves = Join-Path $game 'saves'
    while ($true) {
        $v = Ask 'Which Minecraft version do you play, 26.3 or 26.2?' '26.3'
        if ($v -in '26.3', '26.2') { break }
        Say 'Please type 26.3 or 26.2.'
    }
    $Settings.minecraft = $v
    SaveJson $SettingsFile $Settings
}

# ---------- installing ----------
function InstallJava {
    $script:Java = if ($env:TTD_PREGEN_JAVA) { $env:TTD_PREGEN_JAVA } else { Join-Path $Root 'java\bin\java.exe' }
    if (Test-Path -LiteralPath $Java) { return }
    Step 'Java 25 (kept inside this folder, nothing is installed on Windows)'
    $asset = @(GetJson 'https://api.adoptium.net/v3/assets/latest/25/hotspot?os=windows&architecture=x64&image_type=jre' | ForEach-Object { $_ })[0].binary.package
    $zip = Join-Path $Root 'java.zip'
    Download $asset.link $zip
    if ((Sha256 $zip) -ne $asset.checksum) { Remove-Item -LiteralPath $zip; Fail 'The Java download was damaged. Run this again.' }
    $tmp = Join-Path $Root 'java-tmp'
    if (Test-Path -LiteralPath $tmp) { Remove-Item -LiteralPath $tmp -Recurse -Force }
    [IO.Compression.ZipFile]::ExtractToDirectory($zip, $tmp)
    Move-Item -LiteralPath @(Get-ChildItem -LiteralPath $tmp -Directory)[0].FullName -Destination (Join-Path $Root 'java')
    Remove-Item -LiteralPath $tmp -Recurse -Force
    Remove-Item -LiteralPath $zip -Force
}
function InstallServer {
    $jar = Join-Path $Server 'server.jar'
    $mark = Join-Path $Server 'server-version.txt'
    try {
        $loader = @(GetJson "https://meta.fabricmc.net/v2/versions/loader/$($Settings.minecraft)" | ForEach-Object { $_ } | Where-Object { $_.loader.stable })[0].loader.version
        $installer = @(GetJson 'https://meta.fabricmc.net/v2/versions/installer' | ForEach-Object { $_ } | Where-Object { $_.stable })[0].version
    } catch {
        if ((Test-Path -LiteralPath $jar) -and [IO.File]::ReadAllText($mark) -like "$($Settings.minecraft)/*") { Warn 'Could not check for a newer Fabric server; using the one that is here.'; return }
        Fail 'Could not reach fabricmc.net. Check your internet connection and run this again.'
    }
    $want = "$($Settings.minecraft)/$loader/$installer"
    if ((Test-Path -LiteralPath $jar) -and (Test-Path -LiteralPath $mark) -and [IO.File]::ReadAllText($mark) -eq $want) { return }
    Step "Fabric server for Minecraft $($Settings.minecraft)"
    Download "https://meta.fabricmc.net/v2/versions/loader/$want/server/jar" "$jar.new"
    Move-Item -LiteralPath "$jar.new" -Destination $jar -Force
    WriteText $mark $want
}
function LatestRelease($repo) {
    $dirs = @(RepoFiles $repo 'releases' | Where-Object { $_.type -eq 'dir' -and $_.name -match '^\d+(\.\d+)+$' } | Sort-Object { [version]$_.name } -Descending)
    if ($dirs.Count -eq 0) { Fail "No release was found in $repo." }
    foreach ($sub in @(RepoFiles $repo $dirs[0].path | Where-Object { $_.type -eq 'dir' })) {
        # The folder is named after the game versions it supports, such as 26.2-26.3.
        $ends = $sub.name -split '-'
        $mc = [version]$Settings.minecraft
        if ($ends[0] -match '^\d+\.\d+$' -and $mc -ge [version]$ends[0] -and $mc -le [version]$ends[-1]) { return @{ Version = $dirs[0].name; Path = $sub.path } }
    }
    Fail "The newest release in $repo does not support Minecraft $($Settings.minecraft)."
}
function InstallTtd {
    $rel = LatestRelease $TtdRepo
    $sums = @(RepoFiles $TtdRepo $rel.Path | Where-Object { $_.name -like 'SHA256SUMS*' })[0]
    $line = @((Invoke-RestMethod -Uri (RawUrl $TtdRepo $sums.path) -Headers $Headers -UseBasicParsing) -split "`n" | Where-Object { $_ -match "-$Build\+" })[0]
    $sha, $name = $line.Trim() -split '\s+', 2
    $target = Join-Path $Mods $name
    if (-not ((Test-Path -LiteralPath $target) -and (Sha256 $target) -eq $sha)) {
        Step "Turbocharged Terrain Diffusion $($rel.Version) ($Build)"
        $parts = @(RepoFiles $TtdRepo "$($rel.Path)/$Build" | Where-Object { $_.name -match '\.part\d+$' } | Sort-Object { [int]($_.name -replace '^.*\.part', '') })
        if ($parts.Count -eq 0) { Fail 'The parts of the Terrain Diffusion jar were not found.' }
        $tmp = Join-Path $Root 'download'
        MakeDir $tmp
        $joined = Join-Path $tmp $name
        $out = [IO.File]::Create($joined)
        try {
            $i = 0
            foreach ($p in $parts) {
                $i++
                $file = Join-Path $tmp $p.name
                if (-not ((Test-Path -LiteralPath $file) -and (Get-Item -LiteralPath $file).Length -eq $p.size)) {
                    Say "Part $i of $($parts.Count)"
                    Download (RawUrl $TtdRepo $p.path) $file
                }
                $in = [IO.File]::OpenRead($file)
                try { $in.CopyTo($out) } finally { $in.Dispose() }
            }
        } finally { $out.Dispose() }
        if ((Sha256 $joined) -ne $sha) { Remove-Item -LiteralPath $tmp -Recurse -Force; Fail 'The Terrain Diffusion download was damaged. Run this again.' }
        Move-Item -LiteralPath $joined -Destination $target -Force
        Remove-Item -LiteralPath $tmp -Recurse -Force
    }
    $Settings.ttd = $name
}
function InstallVast {
    $rel = LatestRelease $VsRepo
    $file = @(RepoFiles $VsRepo $rel.Path | Where-Object { $_.name -like '*.jar' })[0]
    $target = Join-Path $Mods $file.name
    if (-not ((Test-Path -LiteralPath $target) -and (GitSha $target) -eq $file.sha)) {
        Step "Vast Structures + Expeditions $($rel.Version)"
        Download (RawUrl $VsRepo $file.path) "$target.new"
        if ((GitSha "$target.new") -ne $file.sha) { Remove-Item -LiteralPath "$target.new"; Fail 'The Vast Structures download was damaged. Run this again.' }
        Move-Item -LiteralPath "$target.new" -Destination $target -Force
    }
    $Settings.vast = $file.name
}
function InstallMods {
    MakeDir $Mods
    try { InstallTtd; InstallVast; SaveJson $SettingsFile $Settings } catch {
        $have = $Settings.ttd -and $Settings.vast -and (Test-Path -LiteralPath (Join-Path $Mods $Settings.ttd)) -and (Test-Path -LiteralPath (Join-Path $Mods $Settings.vast))
        if (-not $have) { if ("$_" -like 'STOP:*') { throw }; Fail "Could not download the mods: $_" }
        Warn "Could not check for newer mods; using the ones that are here. ($("$_" -replace '^STOP:', ''))"
    }
}
function CheckMods {
    # Older or second copies of our own mods would stop the server, so they are moved out (never deleted).
    foreach ($m in (ModList $Mods)) {
        $ours = $m.Id -in 'terrain-diffusion-mc', 'td_mods_bundle', 'td_vast_structures', 'td_expeditions'
        if ($ours -and $m.File.Name -ne $Settings.ttd -and $m.File.Name -ne $Settings.vast) {
            $old = Join-Path $Root 'old mods'
            MakeDir $old
            Move-Item -LiteralPath $m.File.FullName -Destination (Join-Path $old $m.File.Name) -Force
            Say "Moved $($m.File.Name) to 'old mods' because this setup already has that mod."
        }
    }
    $opened = $false
    while ($true) {
        $ids = @(ModList $Mods | ForEach-Object { $_.Id })
        $missing = @()
        if ($ids -notcontains 'fabric-api') { $missing += 'Fabric API' }
        if ($ids -notcontains 'chunky') { $missing += 'Chunky' }
        if ($missing.Count -eq 0) { break }
        Step 'Now add your other mods'
        Say "Copy your mods into this folder: $Mods" 'White'
        Say "Still missing: $($missing -join ' and ') (for Minecraft $($Settings.minecraft)). The world cannot be generated without them." 'Yellow'
        Say 'Also add every mod that changes the world or adds blocks. C2ME and Lithium make it faster.'
        Say 'Leave out Sodium, Iris, Voxy, minimaps and other mods that only change what you see.'
        if (-not $opened -and $OnWindows -and -not $env:TTD_NOPAUSE) { Start-Process explorer.exe "`"$Mods`""; $opened = $true }
        [void](Ask 'Press Enter when the mods are in the folder')
    }
}
function CheckGpu {
    if ($Build -ne 'cuda' -or -not $OnWindows) { return }
    foreach ($dll in 'cudart64_12.dll', 'cudnn64_8.dll') {
        $found = $false
        foreach ($p in ($env:PATH -split ';')) { if ($p.Trim() -and [IO.File]::Exists($p.Trim().Trim('"').TrimEnd('\') + '\' + $dll)) { $found = $true } }
        if (-not $found) { Warn "$dll was not found on your PATH. The CUDA mod needs it: see CUDA_INSTALL.md in the Terrain Diffusion repository. If your game already uses the graphics card, just carry on." }
    }
}
function AcceptEula {
    if (-not $Settings.eula) {
        Step 'Minecraft EULA'
        Say 'Running a Minecraft server means agreeing to the Minecraft EULA: https://aka.ms/MinecraftEULA'
        if (-not (AskYes 'Do you agree to the Minecraft EULA?' $false)) { Fail 'The server cannot run without agreeing to the EULA.' }
        $Settings.eula = $true
        SaveJson $SettingsFile $Settings
    }
    WriteText (Join-Path $Server 'eula.txt') "eula=true`n"
}

# ---------- jobs ----------
function SetTtdConfig($values) {
    MakeDir $Config
    $path = Join-Path $Config 'terrain-diffusion-mc.properties'
    $lines = @()
    if (Test-Path -LiteralPath $path) { $lines = @([IO.File]::ReadAllLines($path)) }
    foreach ($key in $values.Keys) {
        $lines = @($lines | Where-Object { $_ -notmatch ('^\s*' + [regex]::Escape($key) + '\s*[=:]') })
        $lines += "$key=$($values[$key])"
    }
    WriteText $path (($lines -join "`n") + "`n")
}
function CopyGameConfig {
    # New chunks follow these files, so the server must use the same ones as the game.
    $game = Split-Path -Parent $Settings.saves
    MakeDir $Config
    $copied = $false
    foreach ($name in 'terrain-diffusion-mc.properties', 'td_expeditions.json') {
        $from = Join-Path (Join-Path $game 'config') $name
        $to = Join-Path $Config $name
        if (Test-Path -LiteralPath $from) { Copy-Item -LiteralPath $from -Destination $to -Force; $copied = $true }
        elseif (Test-Path -LiteralPath $to) { Remove-Item -LiteralPath $to -Force }
    }
    $rules = Join-Path (Join-Path $game 'config') 'terrain-diffusion-mc'
    if (Test-Path -LiteralPath $rules) {
        $to = Join-Path $Config 'terrain-diffusion-mc'
        if (Test-Path -LiteralPath $to) { Remove-Item -LiteralPath $to -Recurse -Force }
        Copy-Item -LiteralPath $rules -Destination $to -Recurse
    }
    if ($copied) { Say 'Using the Terrain Diffusion settings from your game.' }
    # The AI models (about 2 GB) are the same files, so take them from the game instead of downloading them again.
    $models = Join-Path $game 'terrain-diffusion-models'
    $here = Join-Path $Server 'terrain-diffusion-models'
    if ((Test-Path -LiteralPath $models) -and -not (Test-Path -LiteralPath $here)) {
        Say 'Copying the AI models from your game...'
        Copy-Item -LiteralPath $models -Destination "$here.new" -Recurse
        Move-Item -LiteralPath "$here.new" -Destination $here
    }
    $theirs = TtdVersion (Join-Path $game 'mods')
    $ours = TtdVersion $Mods
    if ($theirs -and $theirs -ne $ours) {
        Warn "Your game has Terrain Diffusion $theirs and this setup has $ours. Chunks you explore later would not line up, so put the new jar in your game's mods folder before you play. It is in $Mods"
    }
}
function SafeName($name) {
    $n = ($name -replace '[^A-Za-z0-9 _\-\(\)]', '').Trim()
    if ($n.Length -gt 60) { $n = $n.Substring(0, 60).Trim() }
    if ($n -match '^(con|prn|aux|nul|com\d|lpt\d)$' -or $n -in 'mods', 'config', 'libraries', 'logs', 'versions', 'terrain-diffusion-models') { $n = "$n world" }
    return $n
}
function AskArea($job) {
    Step 'How much to generate'
    Say 'The radius is in blocks, from the middle to each side:'
    foreach ($r in 1000, 2000, 5000) { $c = 2 * [math]::Ceiling($r / 16) + 1; Say ("  {0,5}  ->  {1:N0} x {1:N0} blocks, about {2:N0} chunks" -f $r, (2 * $r), ($c * $c)) }
    $job.radius = AskInt 'Radius' 2000 16 100000
    while ($true) {
        $c = Ask 'Middle of the area: press Enter for the world spawn, or type X Z' 'spawn'
        if ($c -eq 'spawn') { $job.center = 'spawn'; break }
        if ($c -match '^\s*(-?\d{1,8})[\s,]+(-?\d{1,8})\s*$') { $job.center = "$($Matches[1]) $($Matches[2])"; break }
        Say 'Type two numbers, such as 0 0, or just press Enter.'
    }
}
function NewJob {
    return [pscustomobject]@{ kind = ''; world = ''; stage = 'ready'; radius = 0; center = 'spawn'; seed = ''; scale = 3; gamemode = 'survival'; difficulty = 'normal'; cheats = $false; origin = ''; originTime = '' }
}
function NewWorldJob {
    $job = NewJob
    $job.kind = 'new'
    Step 'New world'
    while ($true) {
        $job.world = SafeName (Ask 'World name' 'Pregenerated World')
        if (-not $job.world) { Say 'Please use letters and numbers.'; continue }
        if ((Test-Path -LiteralPath (Join-Path $Server $job.world)) -or (Test-Path -LiteralPath (Join-Path $Settings.saves $job.world))) { Say "There is already a world called '$($job.world)'. Pick another name."; continue }
        break
    }
    $job.seed = Ask 'Seed (press Enter for a random one)'
    if (-not $job.seed) {
        $b = New-Object byte[] 8
        [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b)
        $job.seed = "$([BitConverter]::ToInt64($b, 0))"
    }
    $job.scale = AskInt 'World scale (1 = smallest mountains, 6 = biggest)' 3 1 6
    $creative = (Ask 'Survival or creative? (s/c)' 's') -match '^c'
    $job.gamemode = if ($creative) { 'creative' } else { 'survival' }
    $job.difficulty = switch -Regex (Ask 'Difficulty: peaceful, easy, normal or hard' 'normal') { '^p' { 'peaceful' } '^e' { 'easy' } '^h' { 'hard' } default { 'normal' } }
    $job.cheats = AskYes 'Allow cheats (commands)?' $creative
    CopyGameConfig
    $v = [ordered]@{ 'worldgen.compress_world' = 'false'; 'worldgen.world_compression' = '0'; 'worldgen.compress_biomes' = 'false'; 'worldgen.biome_scrunch' = '0'; 'erosion.enabled' = 'true'; 'caves.mining_strata' = 'true'; 'shafts.towers' = 'true' }
    Say 'The other choices from the Customize screen are: Compress World off, Compress Biomes off, Mountain Erosion on, Mining caves on, Mineshaft towers on.'
    if (AskYes 'Do you want to change any of them?' $false) {
        if (AskYes 'Compress World (same heights, narrower and steeper mountains)?' $false) { $v['worldgen.compress_world'] = 'true'; $v['worldgen.world_compression'] = "$(AskInt 'How much, 2 to 6 (0 = recommended)' 0 0 6)" }
        if (AskYes 'Compress Biomes (more biomes in a small area)?' $false) { $v['worldgen.compress_biomes'] = 'true'; $v['worldgen.biome_scrunch'] = "$(AskInt 'Scrunch Factor, 2 to 6 (0 = recommended)' 0 0 6)" }
        $v['erosion.enabled'] = "$(AskYes 'Mountain Erosion?')".ToLower()
        $v['caves.mining_strata'] = "$(AskYes 'Mining caves? (n = classic caves)')".ToLower()
        $v['shafts.towers'] = "$(AskYes 'Mineshaft towers?')".ToLower()
    }
    SetTtdConfig $v
    AskArea $job
    return $job
}
function ExistingWorldJob {
    $job = NewJob
    $job.kind = 'existing'
    Step 'World from your game'
    $worlds = @(Get-ChildItem -LiteralPath $Settings.saves -Directory | Where-Object { Test-Path -LiteralPath (Join-Path $_.FullName 'level.dat') } | Sort-Object { (Get-Item -LiteralPath (Join-Path $_.FullName 'level.dat')).LastWriteTime } -Descending)
    if ($worlds.Count -eq 0) { Fail "No worlds were found in $($Settings.saves)." }
    for ($i = 0; $i -lt $worlds.Count; $i++) { Say "  $($i + 1). $($worlds[$i].Name)" 'White' }
    $world = $worlds[(AskInt 'Which one? The first is the last played' 1 1 $worlds.Count) - 1]
    WaitUntilClosed $world.FullName
    $version = WorldVersion $world.FullName
    if ($version -and $version -ne $Settings.minecraft) { Fail "This world was last opened in Minecraft $version, but this setup is for $($Settings.minecraft). Choose 'Change my answers' in the menu, or open the world once in $($Settings.minecraft) first." }
    $job.world = SafeName $world.Name
    if (-not $job.world) { $job.world = 'Imported World' }
    $job.origin = $world.FullName
    $job.originTime = "$((Get-Item -LiteralPath (Join-Path $world.FullName 'level.dat')).LastWriteTimeUtc.Ticks)"
    CopyGameConfig
    AskArea $job
    $work = Join-Path $Server $job.world
    if (Test-Path -LiteralPath $work) {
        $old = Join-Path $Root 'old copies'
        MakeDir $old
        Move-Item -LiteralPath $work -Destination (Join-Path $old (FreeName $old $job.world))
        Say "An earlier working copy of this world was moved to 'old copies'."
    }
    CopyWorld $world.FullName "$work.copying"
    Move-Item -LiteralPath "$work.copying" -Destination $work
    return $job
}
function WriteServerProperties($job) {
    # Only this computer can reach the server, and nobody needs to join it.
    $seed = $job.seed -replace '\\', '\\'
    $p = @("level-name=$($job.world)", "level-seed=$seed", "level-type=terrain-diffusion-mc\:terrain_diffusion_scale_$($job.scale)", "gamemode=$($job.gamemode)", "difficulty=$($job.difficulty)",
        'server-ip=127.0.0.1', 'server-port=25599', 'pause-when-empty-seconds=-1', 'max-tick-time=-1', 'motd=TTD Pregen', 'max-players=1')
    WriteText (Join-Path $Server 'server.properties') (($p -join "`n") + "`n")
}
function ChooseMemory {
    if ($env:TTD_PREGEN_MB) { return [int]$env:TTD_PREGEN_MB }
    $want = 10720
    if (-not $OnWindows) { return $want }
    $os = Get-CimInstance Win32_OperatingSystem
    # Windows only hands out memory that fits in RAM plus the page file. The graphics card work needs about 4 GB on top.
    $free = [int]($os.FreeVirtualMemory / 1024) - 4096
    $total = [int]($os.TotalVisibleMemorySize / 1024)
    $give = [math]::Min($want, [math]::Min($free, [int]($total * 0.6)))
    if ($give -lt $want) {
        Warn ("Windows can only spare {0:N1} GB for this right now, instead of the usual {1:N1} GB." -f ($give / 1024), ($want / 1024))
        Say 'Closing other programs helps, and so does a bigger Windows page file (a custom size of 16384 to 32768 MB).'
        if ($give -lt 5000) { Fail 'That is too little to generate safely; it would crash. Close other programs or make the page file bigger, then run this again.' }
        if (-not (AskYes 'Carry on with less memory? (n = stop so you can close programs first)')) { Fail 'Nothing was generated yet. Run this again when you are ready.' }
    }
    return [int]$give
}
function KeepAwake($on) {
    if (-not $OnWindows) { return }
    try {
        if (-not ('TtdPregen.Power' -as [type])) { Add-Type -Namespace TtdPregen -Name Power -MemberDefinition '[DllImport("kernel32.dll")] public static extern uint SetThreadExecutionState(uint flags);' }
        [void][TtdPregen.Power]::SetThreadExecutionState($(if ($on) { [uint32]2147483649 } else { [uint32]2147483648 }))
    } catch { }
}

# Runs the server until Chunky is done. Returns 'done', 'paused' or an explanation of what went wrong.
function RunServer($job) {
    $resume = $job.stage -eq 'generating'
    $tasks = Join-Path (Join-Path $Config 'chunky') 'tasks'
    if (-not $resume -and (Test-Path -LiteralPath $tasks)) { Remove-Item -LiteralPath $tasks -Recurse -Force }
    while (WorldInUse (Join-Path $Server $job.world)) { [void](Ask 'A server from an earlier run is still saving this world. Give it a minute, then press Enter') }
    if (-not $resume -and $job.kind -eq 'new') {
        # Left over from a start that failed before anything was generated: it may have a wrong spawn point.
        $half = Join-Path $Server $job.world
        if (Test-Path -LiteralPath $half) { Remove-Item -LiteralPath $half -Recurse -Force }
    }
    WriteServerProperties $job
    # The game is closed, so all three AI models fit on an 8 GB card. Swapping them costs about a second each time.
    if ($Build -eq 'cuda') { SetTtdConfig @{ 'inference.offload_models' = 'false' } }
    $mb = ChooseMemory
    Step 'Generating'
    Say "Keep Minecraft closed while this runs. The first start takes a few minutes."
    Say 'Press S to save and stop; run this again later to carry on. Do not close this window with the X.' 'White'
    $info = New-Object Diagnostics.ProcessStartInfo
    $info.FileName = $Java
    $info.Arguments = "-Xmx${mb}m -jar server.jar nogui"
    $info.WorkingDirectory = $Server
    $info.UseShellExecute = $false
    $info.RedirectStandardInput = $true
    $info.RedirectStandardOutput = $true
    $start = @('chunky world minecraft:overworld', 'chunky shape square', $(if ($job.center -eq 'spawn') { 'chunky spawn' } else { "chunky center $($job.center)" }), "chunky radius $($job.radius)", 'chunky start')
    $result = ''; $problem = ''; $ready = $false; $stopping = $false; $giveUp = $null; $oldCtrlC = $null
    try { $oldCtrlC = [Console]::TreatControlCAsInput; [Console]::TreatControlCAsInput = $true } catch { }
    KeepAwake $true
    $proc = [Diagnostics.Process]::Start($info)
    $send = {
        param($commands)
        foreach ($c in $commands) {
            $b = [Text.Encoding]::ASCII.GetBytes("$c`n")
            try { $proc.StandardInput.BaseStream.Write($b, 0, $b.Length); $proc.StandardInput.BaseStream.Flush() } catch { }
        }
    }
    try {
        $read = $proc.StandardOutput.ReadLineAsync()
        while ($true) {
            if ($read.Wait(200)) {
                $line = $read.Result
                if ($null -eq $line) { break }
                $read = $proc.StandardOutput.ReadLineAsync()
                if ($line -match '/(ERROR|FATAL)\]') { Write-Host $line -ForegroundColor Red }
                elseif ($line -match 'Task running for') { Write-Host ($line -replace '^.*?Task running for \S+\s*', '') -ForegroundColor Green }
                else { Write-Host $line -ForegroundColor DarkGray }
                if (-not $ready -and $line -match '\]: Done \(') {
                    $ready = $true
                    if ($stopping) { continue }
                    $job.stage = 'generating'
                    SaveJson $JobFile $job
                    if ($resume) { & $send @('chunky continue') } else { & $send $start }
                } elseif ($line -match 'No tasks to continue') { & $send $start  # finished chunks are skipped quickly
                } elseif ($line -match 'Task finished for minecraft:overworld') {
                    if (-not $stopping) { $result = 'done'; $stopping = $true; & $send @('stop') }
                } elseif ($line -match 'estimated disk space required') {
                    $problem = 'There is not enough free disk space for this radius. Free some space, or start again with a smaller radius.'
                    $stopping = $true; & $send @('stop')
                } elseif ($Build -eq 'cuda' -and -not $stopping -and $line -match 'CUDA not available|no GPU provider|No GPU provider loaded') {
                    $problem = "Terrain Diffusion could not use your graphics card, so the server was stopped. Check that CUDA 12 and cuDNN 8.9.7 are on your PATH (see CUDA_INSTALL.md)."
                    $giveUp = (Get-Date).AddSeconds(20); $stopping = $true; & $send @('stop')
                } elseif ($line -match 'OutOfMemoryError') { $problem = 'The server ran out of memory. Close other programs and run this again to carry on.' }
                elseif ($line -match 'Incompatible mods found|incompatible with the game|potential solution') { $problem = "Some mods in the mods folder do not work together or are for another Minecraft version. The lines above say which." }
                if (-not $giveUp) { continue }
            }
            # Without a graphics card the server hangs on 'stop'. Nothing is generated yet, and this is only the working copy.
            if ($giveUp -and (Get-Date) -gt $giveUp -and -not $proc.HasExited) { $proc.Kill(); $giveUp = $null }
            $stopKey = $false
            try { while ([Console]::KeyAvailable) { $k = [Console]::ReadKey($true); if ($k.Key -eq 'S' -or ($k.Key -eq 'C' -and $k.Modifiers -band [ConsoleModifiers]::Control)) { $stopKey = $true } } } catch { }
            if ($env:TTD_PREGEN_STOPFILE -and (Test-Path -LiteralPath $env:TTD_PREGEN_STOPFILE)) { Remove-Item -LiteralPath $env:TTD_PREGEN_STOPFILE; $stopKey = $true }
            if ($stopKey -and -not $stopping) {
                Say 'Saving and stopping. The server finishes the chunks it is working on first, so this can take a few minutes. Please wait.' 'White'
                $result = 'paused'; $stopping = $true
                & $send @('stop')
            }
        }
        $proc.WaitForExit()
    } finally {
        # If this script itself fails, still ask the server to save.
        if (-not $proc.HasExited) { & $send @('stop'); if (-not $proc.WaitForExit(180000)) { $proc.Kill() } }
        KeepAwake $false
        try { if ($null -ne $oldCtrlC) { [Console]::TreatControlCAsInput = $oldCtrlC } } catch { }
    }
    if ($problem) { return $problem }
    if ($result -eq 'done' -and $proc.ExitCode -ne 0) { return "The server did not close normally (code $($proc.ExitCode)). Run this again to check the world and carry on." }
    if ($result) { return $result }
    return "The server stopped by itself (code $($proc.ExitCode)). The log is $(Join-Path (Join-Path $Server 'logs') 'latest.log'). Run this again to carry on."
}

function DeliverWorld($job) {
    Step 'Putting the world in your game'
    $work = Join-Path $Server $job.world
    $target = $job.world
    if ($job.kind -eq 'new') {
        $target = FreeName $Settings.saves $job.world
        $temp = Join-Path $Settings.saves (FreeName $Settings.saves "$target copying")
        CopyWorld $work $temp
        if ($job.cheats) { AllowCheats $temp }
        Move-Item -LiteralPath $temp -Destination (Join-Path $Settings.saves $target)
        Say "Your new world '$target' is ready. Open Minecraft and it is in the Singleplayer list." 'Green'
    } else {
        $origin = $job.origin
        $name = Split-Path -Leaf $origin
        $same = $false
        if (Test-Path -LiteralPath (Join-Path $origin 'level.dat')) {
            WaitUntilClosed $origin
            $same = "$((Get-Item -LiteralPath (Join-Path $origin 'level.dat')).LastWriteTimeUtc.Ticks)" -eq $job.originTime
        }
        $temp = Join-Path $Settings.saves (FreeName $Settings.saves "$name copying")
        CopyWorld $work $temp
        if (Test-Path -LiteralPath $origin) {
            # Nobody played on the server, so your own player, inventory and world options stay exactly as they were.
            foreach ($keep in 'level.dat', 'level.dat_old', 'icon.png') {
                $f = Join-Path $origin $keep
                if ($same -and (Test-Path -LiteralPath $f)) { Copy-Item -LiteralPath $f -Destination (Join-Path $temp $keep) -Force }
            }
        }
        if ($same) {
            $backups = Join-Path $Root 'backups'
            MakeDir $backups
            $backup = Join-Path $backups (FreeName $backups "$name $(Get-Date -Format 'yyyy-MM-dd HH-mm')")
            Say 'Keeping a backup of the world as it was...'
            CopyWorld $origin $backup
            $aside = Join-Path $Settings.saves (FreeName $Settings.saves "$name before pregen")
            Move-Item -LiteralPath $origin -Destination $aside
            try { Move-Item -LiteralPath $temp -Destination $origin } catch { Move-Item -LiteralPath $aside -Destination $origin; throw }
            Remove-Item -LiteralPath $aside -Recurse -Force
            Say "'$name' now has the new chunks. The world as it was before is in $backup" 'Green'
        } else {
            $target = FreeName $Settings.saves "$name (pregenerated)"
            Move-Item -LiteralPath $temp -Destination (Join-Path $Settings.saves $target)
            Warn "You played '$name' after this started, so it was left alone. The pregenerated copy is a separate world: the folder '$target' in your saves."
        }
    }
    $job.stage = 'delivered'
    SaveJson $JobFile $job
    Say "The same folder also works on another server: $work"
    if (AskYes 'Delete the working copy in the server folder to free space? Your saves keep the world' $false) { Remove-Item -LiteralPath $work -Recurse -Force }
}

function Main {
    Write-Host ''
    Write-Host 'TTD Pregen: generates Terrain Diffusion worlds without opening Minecraft' -ForegroundColor Cyan
    ChooseRoot
    $script:Settings = LoadJson $SettingsFile
    if (-not $Settings) { Fail "The settings file is damaged. Delete $SettingsFile and run this again." }
    MakeDir $Server
    if (-not $Settings.minecraft -or -not (Test-Path -LiteralPath $Settings.saves)) { ChooseGame }

    $job = LoadJson $JobFile
    if ($job -and $job.stage -notin 'delivered', 'dropped' -and -not (Test-Path -LiteralPath (Join-Path $Server $job.world)) -and $job.stage -ne 'ready') { $job = $null }
    if ($job -and $job.stage -in 'ready', 'generating', 'generated') {
        $what = if ($job.stage -eq 'generated') { 'is generated but not in your game yet' } else { 'is not finished' }
        if (-not (AskYes "'$($job.world)' (radius $($job.radius)) $what. Carry on with it?")) {
            Say "It stays in $(Join-Path $Server $job.world)"
            $job.stage = 'dropped'
            SaveJson $JobFile $job
            $job = $null
        }
    } else { $job = $null }

    InstallJava
    if ($job) {
        # Never change the mods halfway through a world.
        if (-not (Test-Path -LiteralPath (Join-Path $Mods $Settings.ttd))) { Fail "The Terrain Diffusion jar this world was started with is missing: $($Settings.ttd)" }
        CheckMods
    } else {
        InstallServer
        InstallMods
        CheckMods
    }
    CheckGpu
    AcceptEula

    if (-not $job) {
        while ($true) {
            Step 'What do you want to do?'
            Say '  1. Make a new world' 'White'
            Say '  2. Generate more of a world from your game' 'White'
            Say '  3. Change my answers (Minecraft folder and version)' 'White'
            $choice = AskInt 'Type 1, 2 or 3' 1 1 3
            if ($choice -ne 3) { break }
            ChooseGame
            InstallServer
            InstallMods
            CheckMods
        }
        $job = if ($choice -eq 1) { NewWorldJob } else { ExistingWorldJob }
        SaveJson $JobFile $job
    }
    if ($job.stage -ne 'generated') {
        $result = RunServer $job
        if ($result -eq 'paused') { Say ''; Say 'Saved. Run TTD-Pregen again to carry on where it stopped.' 'Green'; return }
        if ($result -ne 'done') { Fail $result }
        $job.stage = 'generated'
        SaveJson $JobFile $job
    }
    DeliverWorld $job
}

try { Main; $code = 0 } catch {
    $code = 1
    Write-Host ''
    $text = "$_"
    if ($text -like 'STOP:*') { Write-Host $text.Substring(5) -ForegroundColor Red }
    else { Write-Host "Something went wrong: $text" -ForegroundColor Red; Write-Host $_.ScriptStackTrace -ForegroundColor DarkGray }
}
exit $code
