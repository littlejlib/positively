# Publish a positively release that `positively self-install` and `positively update` pick up. Run from this folder:
#
#     .\release.ps1                  build, checksum and publish the version in pom.xml
#     .\release.ps1 -DryRun          build and checksum only; show what would be published
#     .\release.ps1 -SkipNative      reuse build\native\positively.dll (it must be from this commit)
#     .\release.ps1 -Changes f.md    put f.md (what changed in this release) at the top of the release notes
#
# One release carries everything an installed positively needs: positively.exe, the shaded jar it falls back to
# (positively.jar), the native library zip it runs on Windows (positively-windows-x86_64-<sha8>.dll.zip), the update
# file its `update` reads at releases/latest/download/ (positively.update.json), version.txt and SHA256SUMS. The
# exe is built by jr-maven-plugin (profiles jrexe + jrnative in pom.xml) with the SHA-256 of exactly that jar and
# library baked in. Asset names other than the library zip never change between releases.
#
# $env:GH names the GitHub CLI to use (default: gh). Requires a clean, pushed working tree: a release must match a
# public commit. After publishing, every asset URL is fetched and checked against SHA256SUMS.

param([switch]$DryRun, [switch]$SkipNative, [string]$Changes)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

$gh = if ($env:GH) { $env:GH } else { 'gh' }
$version = ([xml](Get-Content pom.xml)).project.version
if ($version -match '-') { throw "version $version is a pre-release; this script publishes stable releases only" }
$tag = "v$version"
$repo = 'littlejlib/positively'
$out = Join-Path $PSScriptRoot 'target\jr\release'

function Sha([string]$ref) { @(git rev-parse $ref) | Where-Object { $_ -match '^[0-9a-f]{40}$' } | Select-Object -Last 1 }

if (-not $DryRun) {
    $dirty = @(git status --porcelain) | Where-Object { $_ -match '^[ MADRCU?!]{2} ' }
    if ($dirty) { throw "the working tree is not clean - commit first, so the release matches a public commit:`n$($dirty -join "`n")" }
    git fetch -q origin
    if ((Sha HEAD) -ne (Sha '@{u}')) { throw 'HEAD is not pushed - push first' }
}

if (-not $SkipNative) {
    Write-Host "building the native library (-O2, a few minutes)"
    cmd /c "`"$PSScriptRoot\build-native.cmd`" > build-native.log 2>&1"
    if ($LASTEXITCODE -ne 0) { throw 'build-native.cmd failed - see build-native.log' }
}
if (-not (Test-Path build\native\positively.dll)) { throw 'no build\native\positively.dll' }

Write-Host "building $tag"
$ErrorActionPreference = 'Continue'   # Lombok inside javac prints an Unsafe warning on stderr; only the exit code counts
& mvn -B -q '-Djrexe' '-Djrnative' '-Djr.source=url' clean package 2>&1 | Where-Object { "$_" -notmatch 'sun\.misc\.Unsafe|lombok\.permit' } | ForEach-Object { "$_" }
$ErrorActionPreference = 'Stop'
if ($LASTEXITCODE -ne 0) { throw 'mvn package failed' }

foreach ($f in @('positively.exe', 'positively.jar', 'version.txt', 'SHA256SUMS', 'positively.update.json')) {
    if (-not (Test-Path (Join-Path $out $f))) { throw "the release folder has no $f - see the jr:exe output above" }
}
if (-not (Get-ChildItem $out -Filter 'positively-windows-x86_64-*.dll.zip')) { throw 'the release folder has no native library zip' }
$sums = Get-Content (Join-Path $out 'SHA256SUMS') | Where-Object { $_ -match '^[0-9a-f]{64}  ' }
Get-ChildItem $out | ForEach-Object { Write-Host ('  {0,-48} {1,7:N1} MB' -f $_.Name, ($_.Length / 1MB)) }
if ($DryRun) { Write-Host "dry run - nothing published. Assets are in $out"; return }

$download = "https://github.com/$repo/releases/latest/download"
$notes = "Install on Windows, in cmd or PowerShell (curl.exe ships with Windows 10 and 11; no installer):`n`n    curl.exe -fLo positively.exe $download/positively.exe`n    .\positively.exe self-install`n`n" +
         "Update later with ``positively update``. On macOS and Linux: ``java -jar positively.jar`` (Java 25).`n"
if ($Changes) { $notes = (Get-Content $Changes -Raw) + "`n`n" + $notes }
$notesFile = Join-Path $out '..\release-notes.md'
[IO.File]::WriteAllText($notesFile, $notes)

$assets = Get-ChildItem $out -File | ForEach-Object { $_.FullName }
$ErrorActionPreference = 'Continue'
& $gh release create $tag @assets --repo $repo --title "positively $version" --notes-file $notesFile --target (Sha HEAD) --latest
if ($LASTEXITCODE -ne 0) { throw 'gh release create failed' }

Write-Host "verifying every asset URL"
$bad = 0
foreach ($line in $sums) {
    $hash, $name = $line -split '  ', 2
    $tmp = Join-Path $env:TEMP "positively-verify-$name"
    & curl.exe -fsSL --retry 5 --retry-all-errors -o $tmp "https://github.com/$repo/releases/download/$tag/$name"
    $got = if ($LASTEXITCODE -eq 0) { (Get-FileHash $tmp -Algorithm SHA256).Hash.ToLower() } else { 'download failed' }
    Remove-Item $tmp -ErrorAction SilentlyContinue
    if ($got -ne $hash) { Write-Host "  BAD  $name ($got)"; $bad++ } else { Write-Host "  ok   $name" }
}
foreach ($name in @('positively.update.json', 'SHA256SUMS', 'positively.exe')) {
    & curl.exe -fsSL --retry 5 --retry-all-errors -o NUL "$download/$name"
    if ($LASTEXITCODE -ne 0) { Write-Host "  BAD  latest/download/$name"; $bad++ } else { Write-Host "  ok   latest/download/$name" }
}
if ($bad) { throw "$bad asset(s) did not verify - re-upload with: $gh release upload $tag <file> --clobber --repo $repo" }

Write-Host "waiting until latest/download serves $version"
$seen = ''
for ($i = 0; $i -lt 30; $i++) {
    try { $seen = (Invoke-RestMethod -Uri "$download/positively.update.json?nocache=$(Get-Random)").channels.stable } catch { $seen = '' }
    if ($seen -eq $version) { break }
    Start-Sleep -Seconds 10
}
if ($seen -ne $version) { Write-Host "  latest/download still serves '$seen'; positively update will see $version once GitHub catches up" }
else { Write-Host "  ok   latest/download serves $version" }
Write-Host "published ${tag}: https://github.com/$repo/releases/tag/$tag"
