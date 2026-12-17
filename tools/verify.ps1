[CmdletBinding()]
param([string]$JavaHome = $env:JAVA_HOME)

$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path -Parent $PSScriptRoot
$manifest = Get-Content -LiteralPath (Join-Path $repoRoot 'source-manifest.json') -Raw | ConvertFrom-Json

foreach ($entry in $manifest.files) {
    $file = Join-Path $repoRoot $entry.path
    if (-not (Test-Path -LiteralPath $file -PathType Leaf)) { throw "Missing source file: $($entry.path)" }
    $actual = (Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($actual -ne $entry.sha256) { throw "Source hash mismatch: $($entry.path)" }
}

$contentFiles = @(Get-ChildItem -LiteralPath $repoRoot -Recurse -File -Force | Where-Object {
    $_.FullName -notmatch '[\\/](\.git|\.build)[\\/]' -and $_.Extension -in @('.md','.java','.json','.ps1','.yml')
})
foreach ($file in $contentFiles) {
    $content = Get-Content -LiteralPath $file.FullName -Raw
    if ($content -match '[\p{IsCJKUnifiedIdeographs}\p{IsCJKUnifiedIdeographsExtensionA}\p{IsCJKCompatibilityIdeographs}]') {
        throw "Non-English CJK text found: $($file.Name)"
    }
    if ($content -match '(?i)([A-Z]:[\\/]Users[\\/]|gh[pousr]_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|-----BEGIN [A-Z ]*PRIVATE KEY-----)') {
        throw "Local path or credential-like material found: $($file.Name)"
    }
    if ($file.Extension -eq '.json') { $null = $content | ConvertFrom-Json -AsHashtable -Depth 100 }
    if ($file.Extension -eq '.md') {
        foreach ($match in [regex]::Matches($content, '\]\(([^)]+)\)')) {
            $target = $match.Groups[1].Value
            if ($target -match '^(https?://|#)') { continue }
            $target = ($target -split '#')[0]
            if (-not (Test-Path -LiteralPath (Join-Path $file.DirectoryName $target))) {
                throw "Broken documentation link: $target"
            }
        }
    }
}

$assets = Join-Path $repoRoot 'src/gameTest/resources/assets'
function Assert-Resource([string]$Id, [string]$Category, [string]$Extension) {
    if ($Id.StartsWith('#') -or $Id.StartsWith('minecraft:')) { return }
    $parts = $Id.Split(':', 2)
    if ($parts.Length -ne 2) { throw "Unqualified resource: $Id" }
    $file = Join-Path $assets "$($parts[0])/$Category/$($parts[1])$Extension"
    if (-not (Test-Path -LiteralPath $file -PathType Leaf)) { throw "Missing resource: $Id" }
}
foreach ($file in Get-ChildItem -LiteralPath $assets -Recurse -File -Filter '*.json') {
    $data = Get-Content -LiteralPath $file.FullName -Raw | ConvertFrom-Json -AsHashtable -Depth 100
    if ($file.FullName -match '[\\/]blockstates[\\/]') {
        foreach ($variant in $data.variants.GetEnumerator()) {
            foreach ($model in @($variant.Value)) { Assert-Resource $model.model 'models' '.json' }
        }
        if ($file.BaseName -match 'controller') {
            if ($data.variants.Count -ne 8) { throw "Incomplete controller variants: $($file.Name)" }
            foreach ($facing in @('north','east','south','west')) {
                foreach ($formed in @('true','false')) {
                    if (-not $data.variants.Contains("facing=$facing,formed=$formed")) {
                        throw "Missing controller variant: $facing/$formed"
                    }
                }
            }
        }
    }
    if ($file.FullName -match '[\\/]models[\\/]') {
        if ($data.parent) { Assert-Resource $data.parent 'models' '.json' }
        if ($data.textures) {
            foreach ($texture in $data.textures.GetEnumerator()) { Assert-Resource $texture.Value 'textures' '.png' }
        }
    }
}

if ([string]::IsNullOrWhiteSpace($JavaHome)) { throw 'Set JAVA_HOME to a JDK 21 installation.' }
$java = Join-Path $JavaHome 'bin/java'
$javac = Join-Path $JavaHome 'bin/javac'
$classDirectory = Join-Path $repoRoot '.build/core'
New-Item -ItemType Directory -Path $classDirectory -Force | Out-Null
$packagePath = 'cn/blockforge/generated/limitism/machine/multiblock'
$sources = @('GridPos','MultiblockBlueprint','MultiblockHatchRole','MultiblockStructureValidator') | ForEach-Object {
    Join-Path $repoRoot "src/main/java/$packagePath/$_.java"
}
$sources += Join-Path $repoRoot "src/test/java/$packagePath/MultiblockStructureValidatorTest.java"
& $javac --release 21 -d $classDirectory @sources
if ($LASTEXITCODE -ne 0) { throw "Core compilation failed: $LASTEXITCODE" }
& $java -cp $classDirectory cn.blockforge.generated.limitism.machine.multiblock.MultiblockStructureValidatorTest
if ($LASTEXITCODE -ne 0) { throw "Core test failed: $LASTEXITCODE" }

Write-Output "PASS: $($manifest.files.Count) copied-file hashes; English-only text; local links; JSON/model/texture references; controller variants; independent structural core test."
Write-Output 'Full Minecraft integration and host GameTests were not run by this script.'
