param(
    [Parameter(Mandatory)]
    [long]$LessonId,

    [Parameter(Mandatory)]
    [string]$FileUrl,

    [string]$ApiKey = $env:DASHSCOPE_API_KEY,
    [string]$TranscriptModel = "paraformer-v2",
    [string]$SummaryModel = "qwen-turbo",
    [string[]]$LanguageHints = @("zh"),
    [string]$OutputRoot,
    [string]$PublicUrlBase,
    [int]$PollIntervalSeconds = 5,
    [int]$PollTimeoutMinutes = 60,
    [int]$ChunkCharLimit = 12000,
    [switch]$SkipSummary,
    [switch]$ForceTranscription
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
if (-not $OutputRoot) {
    $OutputRoot = Join-Path $repoRoot "frontend\user-app\src\static\ai-assets\lesson-$LessonId"
}
if (-not $PublicUrlBase) {
    $PublicUrlBase = "/static/ai-assets/lesson-$LessonId"
}

$rawJsonPath = Join-Path $OutputRoot "transcript.raw.json"
$srtPath = Join-Path $OutputRoot "lesson.srt"
$vttPath = Join-Path $OutputRoot "lesson.vtt"
$transcriptTextPath = Join-Path $OutputRoot "transcript.txt"
$summaryMarkdownPath = Join-Path $OutputRoot "summary.md"
$summaryJsonPath = Join-Path $OutputRoot "summary.json"
$metadataPath = Join-Path $OutputRoot "metadata.json"
$sqlPath = Join-Path $OutputRoot "upsert-course-lesson-ai-asset.sql"
$summaryCacheDir = Join-Path $OutputRoot "_cache"
$debugDir = Join-Path $OutputRoot "_debug"

function Ensure-Directory {
    param(
        [Parameter(Mandatory)]
        [string]$Path
    )

    if (-not (Test-Path -LiteralPath $Path)) {
        New-Item -ItemType Directory -Path $Path -Force | Out-Null
    }
}

function Read-CachedText {
    param(
        [Parameter(Mandatory)]
        [string]$Path
    )

    if (Test-Path -LiteralPath $Path) {
        return [System.IO.File]::ReadAllText($Path, [System.Text.UTF8Encoding]::new($false))
    }
    return $null
}

function Write-CachedText {
    param(
        [Parameter(Mandatory)]
        [string]$Path,

        [Parameter(Mandatory)]
        [AllowEmptyString()]
        [string]$Text
    )

    $parent = [System.IO.Path]::GetDirectoryName($Path)
    if ($parent -and -not [System.IO.Directory]::Exists($parent)) {
        [System.IO.Directory]::CreateDirectory($parent) | Out-Null
    }
    [System.IO.File]::WriteAllText($Path, $Text, [System.Text.UTF8Encoding]::new($false))
}

function Test-MediaUrlAccessible {
    param(
        [Parameter(Mandatory)]
        [string]$Url
    )

    Write-Host "Checking media url accessibility..."
    $headResponse = Invoke-WebRequest -Uri $Url -Method Head -UseBasicParsing -TimeoutSec 30
    if ($headResponse.StatusCode -lt 200 -or $headResponse.StatusCode -ge 300) {
        throw "Media url is not accessible. HTTP status: $($headResponse.StatusCode)"
    }

    $request = [System.Net.HttpWebRequest]::Create($Url)
    $request.Method = "GET"
    $request.Timeout = 30000
    $request.ReadWriteTimeout = 30000
    $request.AddRange(0, 0)

    $response = $null
    try {
        $response = [System.Net.HttpWebResponse]$request.GetResponse()
        $statusCode = [int]$response.StatusCode
        if ($statusCode -ne 206 -and $statusCode -ne 200) {
            throw "Media url does not support a normal byte range download. HTTP status: $statusCode"
        }
    } finally {
        if ($response) {
            $response.Dispose()
        }
    }
}

function Invoke-DashScopeJson {
    param(
        [Parameter(Mandatory)]
        [ValidateSet("GET", "POST")]
        [string]$Method,

        [Parameter(Mandatory)]
        [string]$Uri,

        [AllowNull()]
        $Body,

        [hashtable]$Headers
    )

    $requestHeaders = @{
        Authorization = "Bearer $ApiKey"
    }
    if ($Headers) {
        foreach ($key in $Headers.Keys) {
            $requestHeaders[$key] = $Headers[$key]
        }
    }

    $bodyBytes = $null
    if ($null -ne $Body) {
        $jsonBody = $Body | ConvertTo-Json -Depth 20
        $bodyBytes = [System.Text.Encoding]::UTF8.GetBytes($jsonBody)
        $requestHeaders["Content-Type"] = "application/json; charset=utf-8"
    }

    if ($Method -eq "GET") {
        $rawResp = Invoke-WebRequest -Method Get -Uri $Uri -Headers $requestHeaders -TimeoutSec 120 -UseBasicParsing
        return ([System.Text.Encoding]::UTF8.GetString($rawResp.RawContentStream.ToArray()) | ConvertFrom-Json)
    }

    try {
        $rawResp = Invoke-WebRequest -Method Post -Uri $Uri -Headers $requestHeaders -Body $bodyBytes -TimeoutSec 120 -UseBasicParsing
        return ([System.Text.Encoding]::UTF8.GetString($rawResp.RawContentStream.ToArray()) | ConvertFrom-Json)
    } catch {
        $debugDir = Join-Path $OutputRoot "_debug"
        if (-not (Test-Path -LiteralPath $debugDir)) {
            New-Item -ItemType Directory -Path $debugDir -Force | Out-Null
        }
        $stamp = (Get-Date).ToString("yyyyMMdd-HHmmss-fff")
        if ($null -ne $bodyBytes) {
            [System.IO.File]::WriteAllBytes((Join-Path $debugDir "request-$stamp.json"), $bodyBytes)
        }
        if ($_.ErrorDetails -and $_.ErrorDetails.Message) {
            [System.IO.File]::WriteAllText((Join-Path $debugDir "response-$stamp.json"), $_.ErrorDetails.Message, [System.Text.UTF8Encoding]::new($false))
        }
        throw
    }
}

function Submit-TranscriptionTask {
    param(
        [Parameter(Mandatory)]
        [string]$Url
    )

    Write-Host "Submitting transcription task..."
    $body = @{
        model = $TranscriptModel
        input = @{
            file_urls = @($Url)
        }
        parameters = @{
            language_hints = $LanguageHints
        }
    }

    $response = Invoke-DashScopeJson `
        -Method POST `
        -Uri "https://dashscope.aliyuncs.com/api/v1/services/audio/asr/transcription" `
        -Body $body `
        -Headers @{ "X-DashScope-Async" = "enable" }

    $taskId = [string]$response.output.task_id
    if ([string]::IsNullOrWhiteSpace($taskId)) {
        throw "DashScope did not return task_id."
    }
    return $taskId
}

function Wait-TranscriptionTask {
    param(
        [Parameter(Mandatory)]
        [string]$TaskId
    )

    Write-Host "Waiting for transcription task $TaskId ..."
    $deadline = (Get-Date).AddMinutes($PollTimeoutMinutes)
    while ((Get-Date) -lt $deadline) {
        $response = Invoke-DashScopeJson `
            -Method GET `
            -Uri "https://dashscope.aliyuncs.com/api/v1/tasks/$TaskId" `
            -Body $null

        $status = [string]$response.output.task_status
        Write-Host ("Task status: {0}" -f $status)
        switch ($status) {
            "SUCCEEDED" { return $response }
            "FAILED" { throw ("Transcription task failed: {0}" -f ($response | ConvertTo-Json -Depth 20)) }
            "CANCELED" { throw "Transcription task was canceled." }
        }

        Start-Sleep -Seconds $PollIntervalSeconds
    }

    throw "Transcription task timed out after $PollTimeoutMinutes minutes."
}

function Download-JsonFile {
    param(
        [Parameter(Mandatory)]
        [string]$Url,

        [Parameter(Mandatory)]
        [string]$DestinationPath
    )

    Write-Host "Downloading transcript json..."
    Invoke-WebRequest -Uri $Url -OutFile $DestinationPath -UseBasicParsing -TimeoutSec 300
}

function Get-TranscriptData {
    param(
        [Parameter(Mandatory)]
        [string]$JsonPath
    )

    $raw = Get-Content -LiteralPath $JsonPath -Raw -Encoding UTF8
    return $raw | ConvertFrom-Json
}

function Get-TranscriptSentences {
    param(
        [Parameter(Mandatory)]
        $TranscriptData
    )

    $sentences = @()
    foreach ($transcript in @($TranscriptData.transcripts)) {
        foreach ($sentence in @($transcript.sentences)) {
            if (-not $sentence) {
                continue
            }
            $text = [string]$sentence.text
            if ([string]::IsNullOrWhiteSpace($text)) {
                continue
            }
            $sentences += [pscustomobject]@{
                begin_time = [int]$sentence.begin_time
                end_time   = [int]$sentence.end_time
                text       = $text.Trim()
            }
        }
    }
    return @($sentences | Sort-Object begin_time, end_time)
}

function Format-SrtTimestamp {
    param(
        [Parameter(Mandatory)]
        [int]$Milliseconds
    )

    $safe = [Math]::Max($Milliseconds, 0)
    $time = [TimeSpan]::FromMilliseconds($safe)
    return "{0:00}:{1:00}:{2:00},{3:000}" -f [int]$time.TotalHours, $time.Minutes, $time.Seconds, $time.Milliseconds
}

function Format-VttTimestamp {
    param(
        [Parameter(Mandatory)]
        [int]$Milliseconds
    )

    $safe = [Math]::Max($Milliseconds, 0)
    $time = [TimeSpan]::FromMilliseconds($safe)
    return "{0:00}:{1:00}:{2:00}.{3:000}" -f [int]$time.TotalHours, $time.Minutes, $time.Seconds, $time.Milliseconds
}

function Write-SrtFile {
    param(
        [Parameter(Mandatory)]
        [array]$Sentences,

        [Parameter(Mandatory)]
        [string]$Path
    )

    $builder = New-Object System.Text.StringBuilder
    for ($i = 0; $i -lt $Sentences.Count; $i++) {
        $item = $Sentences[$i]
        [void]$builder.AppendLine([string]($i + 1))
        [void]$builder.AppendLine(("{0} --> {1}" -f (Format-SrtTimestamp $item.begin_time), (Format-SrtTimestamp $item.end_time)))
        [void]$builder.AppendLine($item.text)
        [void]$builder.AppendLine()
    }
    [System.IO.File]::WriteAllText($Path, $builder.ToString(), [System.Text.UTF8Encoding]::new($false))
}

function Write-VttFile {
    param(
        [Parameter(Mandatory)]
        [array]$Sentences,

        [Parameter(Mandatory)]
        [string]$Path
    )

    $builder = New-Object System.Text.StringBuilder
    [void]$builder.AppendLine("WEBVTT")
    [void]$builder.AppendLine()
    foreach ($item in $Sentences) {
        [void]$builder.AppendLine(("{0} --> {1}" -f (Format-VttTimestamp $item.begin_time), (Format-VttTimestamp $item.end_time)))
        [void]$builder.AppendLine($item.text)
        [void]$builder.AppendLine()
    }
    [System.IO.File]::WriteAllText($Path, $builder.ToString(), [System.Text.UTF8Encoding]::new($false))
}

function Write-TranscriptText {
    param(
        [Parameter(Mandatory)]
        [array]$Sentences,

        [Parameter(Mandatory)]
        [string]$Path
    )

    $content = ($Sentences | ForEach-Object {
        "[{0} - {1}] {2}" -f (Format-VttTimestamp $_.begin_time), (Format-VttTimestamp $_.end_time), $_.text
    }) -join [Environment]::NewLine
    [System.IO.File]::WriteAllText($Path, $content, [System.Text.UTF8Encoding]::new($false))
}

function Split-TranscriptChunks {
    param(
        [Parameter(Mandatory)]
        [array]$Sentences
    )

    $chunks = New-Object System.Collections.Generic.List[string]
    $builder = New-Object System.Text.StringBuilder

    foreach ($item in $Sentences) {
        $line = "[{0} - {1}] {2}" -f (Format-VttTimestamp $item.begin_time), (Format-VttTimestamp $item.end_time), $item.text
        if ($builder.Length -gt 0 -and ($builder.Length + $line.Length + 2) -gt $ChunkCharLimit) {
            $chunks.Add($builder.ToString().Trim()) | Out-Null
            $builder.Clear() | Out-Null
        }
        [void]$builder.AppendLine($line)
    }

    if ($builder.Length -gt 0) {
        $chunks.Add($builder.ToString().Trim()) | Out-Null
    }

    return @($chunks)
}

function Invoke-TextGeneration {
    param(
        [Parameter(Mandatory)]
        [string]$SystemPrompt,

        [Parameter(Mandatory)]
        [string]$UserPrompt
    )

    $body = @{
        model = $SummaryModel
        input = @{
            messages = @(
                @{
                    role    = "system"
                    content = $SystemPrompt
                },
                @{
                    role    = "user"
                    content = $UserPrompt
                }
            )
        }
        parameters = @{
            result_format = "message"
        }
    }

    $response = Invoke-DashScopeJson `
        -Method POST `
        -Uri "https://dashscope.aliyuncs.com/api/v1/services/aigc/text-generation/generation" `
        -Body $body

    $content = [string]$response.output.choices[0].message.content
    if ([string]::IsNullOrWhiteSpace($content)) {
        throw "DashScope text generation returned empty content."
    }
    return $content.Trim()
}

function Merge-SummaryBatch {
    param(
        [Parameter(Mandatory)]
        [string]$SystemPrompt,

        [Parameter(Mandatory)]
        [array]$Summaries,

        [Parameter(Mandatory)]
        [string]$StageLabel
    )

    $batchText = ($Summaries | ForEach-Object {
        if ($_ -is [string]) {
            $_
        } else {
            [string]$_.content
        }
    }) -join "`n`n"

    $userPrompt = @(
        "下面是一组课程摘要，请合并成一份更短、更清晰的中间摘要。",
        "",
        "要求：",
        "1. 只基于已有摘要，不补充外部事实。",
        "2. 输出 6 到 12 条要点。",
        "3. 保留关键概念、步骤、结论。",
        "4. 尽量去重，避免重复表达。",
        "5. 输出 Markdown。",
        "",
        "当前阶段：$StageLabel",
        "",
        "摘要内容：",
        $batchText
    ) -join "`n"

    return Invoke-TextGeneration -SystemPrompt $SystemPrompt -UserPrompt $userPrompt
}

function Build-Summary {
    param(
        [Parameter(Mandatory)]
        [array]$Sentences
    )

    $systemPrompt = @(
        "你是一个课程内容整理助手。",
        "请严格依据提供的转写内容总结，不要补充转写中未明确提到的事实。",
        "输出使用简洁中文 Markdown。"
    ) -join "`n"

    $chunks = Split-TranscriptChunks -Sentences $Sentences
    $chunkSummaries = New-Object System.Collections.Generic.List[object]

    for ($index = 0; $index -lt $chunks.Count; $index++) {
        $chunkCachePath = Join-Path $summaryCacheDir ("chunk-{0:D3}.txt" -f ($index + 1))
        $chunkSummary = Read-CachedText -Path $chunkCachePath
        if ($null -eq $chunkSummary) {
            Write-Host ("Summarizing transcript chunk {0}/{1} ..." -f ($index + 1), $chunks.Count)
            $userPrompt = @(
                "下面是一个长视频中的一段转写内容，请输出这一段的摘要：",
                "",
                "要求：",
                "1. 只基于原文。",
                "2. 提炼 4 到 8 条要点。",
                "3. 保留重要概念、方法、步骤、结论。",
                "4. 如果能看出明显的时间段主题切换，可以顺手点出。",
                "5. 不要因为标题和正文可能不一致而强行贴合标题。",
                "",
                "转写内容：",
                $chunks[$index]
            ) -join "`n"
            $chunkSummary = [string](Invoke-TextGeneration -SystemPrompt $systemPrompt -UserPrompt $userPrompt)
            Write-CachedText -Path $chunkCachePath -Text $chunkSummary
        } else {
            Write-Host ("Reusing cached chunk summary {0}/{1}" -f ($index + 1), $chunks.Count)
        }
        $chunkSummaries.Add([pscustomobject]@{
            index   = $index + 1
            content = $chunkSummary
        }) | Out-Null
    }

    $chunkSummaryText = ($chunkSummaries | ForEach-Object {
        "## 片段 $($_.index)`n$($_.content)"
    }) -join "`n`n"

    $mergeCandidates = @($chunkSummaries | ForEach-Object { [string]$_.content })
    $mergeRound = 1
    while ($mergeCandidates.Count -gt 3) {
        Write-Host ("Compressing summary round {0}, items: {1} ..." -f $mergeRound, $mergeCandidates.Count)
        $nextRound = New-Object System.Collections.Generic.List[string]
        for ($i = 0; $i -lt $mergeCandidates.Count; $i += 3) {
            $endIndex = [Math]::Min($i + 2, $mergeCandidates.Count - 1)
            $batch = @()
            for ($j = $i; $j -le $endIndex; $j++) {
                $batch += $mergeCandidates[$j]
            }
            $batchIndex = [int]($i / 3) + 1
            $mergeCachePath = Join-Path $summaryCacheDir ("merge-r{0:D2}-b{1:D3}.txt" -f $mergeRound, $batchIndex)
            $merged = Read-CachedText -Path $mergeCachePath
            if ($null -eq $merged) {
                $merged = [string](Merge-SummaryBatch -SystemPrompt $systemPrompt -Summaries $batch -StageLabel ("round-{0}-batch-{1}" -f $mergeRound, $batchIndex))
                Write-CachedText -Path $mergeCachePath -Text $merged
            } else {
                Write-Host ("Reusing cached merge result round {0} batch {1}" -f $mergeRound, $batchIndex)
            }
            $nextRound.Add($merged) | Out-Null
        }
        $mergeCandidates = @($nextRound)
        $mergeRound += 1
    }

    $finalSourceText = ($mergeCandidates | ForEach-Object {
        "## 合并摘要`n$_"
    }) -join "`n`n"

    $finalCachePath = Join-Path $summaryCacheDir "final.txt"
    $finalSummary = Read-CachedText -Path $finalCachePath
    if ($null -eq $finalSummary) {
        Write-Host "Generating final summary..."
        $finalPrompt = @(
            "下面是一个完整课程视频的分段摘要，请合并整理成最终版课时总结。",
            "",
            "输出要求：",
            "1. 使用 Markdown。",
            "2. 必须包含以下一级标题：",
            "   - # 课时总结",
            "   - ## 本节概览",
            "   - ## 核心要点",
            "   - ## 方法步骤",
            "   - ## 关键术语",
            "   - ## 可复习问题",
            "3. 「核心要点」写 5 到 10 条。",
            "4. 「方法步骤」如果原文没有明显步骤，就写「原文未明确给出完整步骤」，不要编造。",
            "5. 「可复习问题」给 5 个。",
            "6. 全程只基于已有摘要，不补充外部知识。",
            "7. 不要依赖课时标题来猜内容。",
            "",
            "前面分段摘要已做过中间压缩，以下是用于最终整理的摘要：",
            $finalSourceText
        ) -join "`n"

        $finalSummary = [string](Invoke-TextGeneration -SystemPrompt $systemPrompt -UserPrompt $finalPrompt)
        Write-CachedText -Path $finalCachePath -Text $finalSummary
    } else {
        Write-Host "Reusing cached final summary"
    }

    try {
        $chunkSummariesArray = $chunkSummaries.ToArray()
        $finalSummaryString = [string]$finalSummary
        $result = New-Object -TypeName PSObject
        Add-Member -InputObject $result -MemberType NoteProperty -Name 'chunkSummaries' -Value $chunkSummariesArray
        Add-Member -InputObject $result -MemberType NoteProperty -Name 'finalSummary' -Value $finalSummaryString
        return $result
    } catch {
        $stateLines = @(
            "chunkSummaries null?: " + ($null -eq $chunkSummaries),
            "chunkSummaries type:  " + $(if ($null -ne $chunkSummaries) { $chunkSummaries.GetType().FullName } else { 'n/a' }),
            "chunkSummaries count: " + $(if ($null -ne $chunkSummaries) { $chunkSummaries.Count } else { 'n/a' }),
            "finalSummary null?:   " + ($null -eq $finalSummary),
            "finalSummary type:    " + $(if ($null -ne $finalSummary) { $finalSummary.GetType().FullName } else { 'n/a' }),
            "finalSummary isArray: " + $(if ($null -ne $finalSummary) { ($finalSummary -is [array]) } else { 'n/a' }),
            "finalSummary length:  " + $(if ($null -ne $finalSummary) { $finalSummary.Length } else { 'n/a' }),
            "finalSummary head:    " + $(if ($null -ne $finalSummary) { ([string]$finalSummary).Substring(0, [Math]::Min(120, ([string]$finalSummary).Length)) } else { 'n/a' }),
            "",
            "Inner exception:",
            $_.Exception.ToString()
        ) -join [Environment]::NewLine
        if ([System.IO.Directory]::Exists($debugDir) -eq $false) {
            [System.IO.Directory]::CreateDirectory($debugDir) | Out-Null
        }
        $stamp = (Get-Date).ToString("yyyyMMdd-HHmmss-fff")
        $statePath = Join-Path $debugDir "build-summary-state-$stamp.log"
        [System.IO.File]::WriteAllText($statePath, $stateLines, [System.Text.UTF8Encoding]::new($false))
        Write-Host ("Build-Summary state dump: {0}" -f $statePath)
        throw
    }
}

function ConvertTo-SqlLiteral {
    param(
        [AllowNull()]
        [string]$Value
    )

    if ($null -eq $Value) {
        return "null"
    }
    return "'" + ($Value -replace "'", "''") + "'"
}

function ConvertTo-SqlDateLiteral {
    param(
        [AllowNull()]
        [datetime]$Value
    )

    if ($null -eq $Value) {
        return "null"
    }
    return "'" + $Value.ToString("yyyy-MM-dd HH:mm:ss") + "'"
}

function Write-UpsertSql {
    param(
        [Parameter(Mandatory)]
        [string]$Path,

        [Parameter(Mandatory)]
        [string]$TranscriptStatus,

        [AllowNull()]
        [string]$TranscriptProvider,

        [Parameter(Mandatory)]
        [string]$SourceMediaUrl,

        [AllowNull()]
        [AllowEmptyString()]
        [string]$TranscriptTaskId,

        [Parameter(Mandatory)]
        [string]$TranscriptJsonUrl,

        [Parameter(Mandatory)]
        [string]$SubtitleSrtUrl,

        [Parameter(Mandatory)]
        [string]$SubtitleVttUrl,

        [AllowNull()]
        [string]$AiSummary
    )

    $generatedAt = Get-Date
    $summaryModelValue = if ($SkipSummary) { $null } else { $SummaryModel }
    $summaryGeneratedAtValue = if ($SkipSummary) { $null } else { $generatedAt }
    $transcriptStatusSql = ConvertTo-SqlLiteral $TranscriptStatus
    $transcriptProviderSql = ConvertTo-SqlLiteral $TranscriptProvider
    $sourceMediaUrlSql = ConvertTo-SqlLiteral $SourceMediaUrl
    $transcriptTaskIdSql = ConvertTo-SqlLiteral $TranscriptTaskId
    $transcriptJsonUrlSql = ConvertTo-SqlLiteral $TranscriptJsonUrl
    $subtitleSrtUrlSql = ConvertTo-SqlLiteral $SubtitleSrtUrl
    $subtitleVttUrlSql = ConvertTo-SqlLiteral $SubtitleVttUrl
    $aiSummarySql = ConvertTo-SqlLiteral $AiSummary
    $summaryModelSql = ConvertTo-SqlLiteral $summaryModelValue
    $transcriptGeneratedAtSql = ConvertTo-SqlDateLiteral $generatedAt
    $summaryGeneratedAtSql = ConvertTo-SqlDateLiteral $summaryGeneratedAtValue
    $sql = @(
        "insert into course_lesson_ai_asset (",
        "    lesson_id,",
        "    transcript_status,",
        "    transcript_provider,",
        "    source_media_url,",
        "    transcript_task_id,",
        "    transcript_json_url,",
        "    subtitle_srt_url,",
        "    subtitle_vtt_url,",
        "    ai_summary,",
        "    summary_model,",
        "    transcript_generated_at,",
        "    summary_generated_at,",
        "    created_at,",
        "    updated_at",
        ") values (",
        "    $LessonId,",
        "    $transcriptStatusSql,",
        "    $transcriptProviderSql,",
        "    $sourceMediaUrlSql,",
        "    $transcriptTaskIdSql,",
        "    $transcriptJsonUrlSql,",
        "    $subtitleSrtUrlSql,",
        "    $subtitleVttUrlSql,",
        "    $aiSummarySql,",
        "    $summaryModelSql,",
        "    $transcriptGeneratedAtSql,",
        "    $summaryGeneratedAtSql,",
        "    now(),",
        "    now()",
        ")",
        "on duplicate key update",
        "    transcript_status = values(transcript_status),",
        "    transcript_provider = values(transcript_provider),",
        "    source_media_url = values(source_media_url),",
        "    transcript_task_id = values(transcript_task_id),",
        "    transcript_json_url = values(transcript_json_url),",
        "    subtitle_srt_url = values(subtitle_srt_url),",
        "    subtitle_vtt_url = values(subtitle_vtt_url),",
        "    ai_summary = values(ai_summary),",
        "    summary_model = values(summary_model),",
        "    transcript_generated_at = values(transcript_generated_at),",
        "    summary_generated_at = values(summary_generated_at),",
        "    updated_at = now();"
    ) -join "`n"
    [System.IO.File]::WriteAllText($Path, $sql.Trim() + [Environment]::NewLine, [System.Text.UTF8Encoding]::new($false))
}

if ([string]::IsNullOrWhiteSpace($ApiKey)) {
    throw "DashScope API Key is required. Pass -ApiKey or set DASHSCOPE_API_KEY."
}

Ensure-Directory -Path $OutputRoot
Test-MediaUrlAccessible -Url $FileUrl

$taskId = $null
$transcriptionUrl = $null
$reuseTranscript = (-not $ForceTranscription) -and (Test-Path -LiteralPath $rawJsonPath)

if ($reuseTranscript) {
    Write-Host ("Reusing existing transcript json: {0}" -f $rawJsonPath)
} else {
    $taskId = Submit-TranscriptionTask -Url $FileUrl
    $taskResult = Wait-TranscriptionTask -TaskId $taskId

    $resultItem = @($taskResult.output.results | Where-Object { $_.subtask_status -eq "SUCCEEDED" }) | Select-Object -First 1
    if (-not $resultItem) {
        throw "No successful transcription result was returned."
    }

    $transcriptionUrl = [string]$resultItem.transcription_url
    if ([string]::IsNullOrWhiteSpace($transcriptionUrl)) {
        throw "transcription_url is empty."
    }

    Download-JsonFile -Url $transcriptionUrl -DestinationPath $rawJsonPath
}
$transcriptData = Get-TranscriptData -JsonPath $rawJsonPath
$sentences = Get-TranscriptSentences -TranscriptData $transcriptData
if ($sentences.Count -eq 0) {
    throw "No sentence-level transcript was found in the downloaded json."
}

Write-TranscriptText -Sentences $sentences -Path $transcriptTextPath
Write-SrtFile -Sentences $sentences -Path $srtPath
Write-VttFile -Sentences $sentences -Path $vttPath

$summaryResult = $null
if (-not $SkipSummary) {
    try {
        $summaryResult = Build-Summary -Sentences $sentences
        $finalSummaryText = [string]$summaryResult.finalSummary
        [System.IO.File]::WriteAllText($summaryMarkdownPath, $finalSummaryText + [Environment]::NewLine, [System.Text.UTF8Encoding]::new($false))
        $summaryPayload = [pscustomobject]@{
            lessonId       = $LessonId
            summaryModel   = $SummaryModel
            generatedAt    = (Get-Date).ToString("s")
            chunkSummaries = $summaryResult.chunkSummaries
            finalSummary   = $finalSummaryText
        }
        ($summaryPayload | ConvertTo-Json -Depth 10) | Set-Content -LiteralPath $summaryJsonPath -Encoding UTF8
    } catch {
        $err = $_
        try {
            Ensure-Directory -Path $debugDir
            $stamp = (Get-Date).ToString("yyyyMMdd-HHmmss-fff")
            $errorPath = Join-Path $debugDir "error-$stamp.log"
            $details = @(
                "Time: " + (Get-Date).ToString("o"),
                "Message: " + $err.Exception.Message,
                "Type: " + $err.Exception.GetType().FullName,
                "FullyQualifiedErrorId: " + $err.FullyQualifiedErrorId,
                "",
                "ScriptStackTrace:",
                ([string]$err.ScriptStackTrace),
                "",
                "InvocationInfo.PositionMessage:",
                ([string]$err.InvocationInfo.PositionMessage),
                "",
                "InnerException:",
                $(if ($err.Exception.InnerException) { $err.Exception.InnerException.ToString() } else { "(none)" }),
                "",
                "summaryResult dump:",
                $(if ($summaryResult) { ($summaryResult | Format-List * -Force | Out-String) } else { "(null)" })
            ) -join [Environment]::NewLine
            [System.IO.File]::WriteAllText($errorPath, $details, [System.Text.UTF8Encoding]::new($false))
            Write-Host ("Error details written to: {0}" -f $errorPath) -ForegroundColor Yellow
        } catch {
            Write-Host "Failed to write error log."
        }
        throw
    }
}

$metadataSummaryModel = if ($SkipSummary) { $null } else { $SummaryModel }
$metadataSummaryMd = if ($SkipSummary) { $null } else { "summary.md" }
$metadataSummaryJson = if ($SkipSummary) { $null } else { "summary.json" }

$metadata = [pscustomobject]@{
    lessonId          = $LessonId
    sourceMediaUrl    = $FileUrl
    transcriptModel   = $TranscriptModel
    summaryModel      = $metadataSummaryModel
    taskId            = $taskId
    transcriptionUrl  = $transcriptionUrl
    reusedTranscript  = $reuseTranscript
    publicUrlBase     = $PublicUrlBase
    files             = [pscustomobject]@{
        rawJson       = "transcript.raw.json"
        transcriptTxt = "transcript.txt"
        srt           = "lesson.srt"
        vtt           = "lesson.vtt"
        summaryMd     = $metadataSummaryMd
        summaryJson   = $metadataSummaryJson
        sql           = "upsert-course-lesson-ai-asset.sql"
    }
    generatedAt       = (Get-Date).ToString("s")
}
($metadata | ConvertTo-Json -Depth 10) | Set-Content -LiteralPath $metadataPath -Encoding UTF8

$subtitleSrtUrl = ($PublicUrlBase.TrimEnd("/") + "/lesson.srt")
$subtitleVttUrl = ($PublicUrlBase.TrimEnd("/") + "/lesson.vtt")
$transcriptJsonPublicUrl = ($PublicUrlBase.TrimEnd("/") + "/transcript.raw.json")

Write-UpsertSql `
    -Path $sqlPath `
    -TranscriptStatus "SUCCESS" `
    -TranscriptProvider "BAILIAN_PARAFORMER" `
    -SourceMediaUrl $FileUrl `
    -TranscriptTaskId $taskId `
    -TranscriptJsonUrl $transcriptJsonPublicUrl `
    -SubtitleSrtUrl $subtitleSrtUrl `
    -SubtitleVttUrl $subtitleVttUrl `
    -AiSummary $(if ($summaryResult) { [string]$summaryResult.finalSummary } else { $null })

Write-Host ""
Write-Host "Done."
Write-Host ("Output directory: {0}" -f $OutputRoot)
Write-Host ("SQL file:         {0}" -f $sqlPath)
Write-Host ("VTT subtitle url: {0}" -f $subtitleVttUrl)
