# OCS Session Tracking Viewer
# Usage: .\view-session.ps1 <sessionId>

param(
    [Parameter(Mandatory=$true)]
    [string]$SessionId
)

$API_URL = "http://localhost:8080/api/statistics/session/$SessionId"

function Show-SessionTracking {
    try {
        $session = Invoke-RestMethod -Uri $API_URL -Method Get
        
        Clear-Host
        Write-Host "═══════════════════════════════════════════════════════════════" -ForegroundColor Cyan
        Write-Host "           SESSION TRACKING: $($session.sessionId)" -ForegroundColor Cyan
        Write-Host "═══════════════════════════════════════════════════════════════" -ForegroundColor Cyan
        Write-Host ""
        
        # Session Identity
        Write-Host "┌─ SESSION IDENTITY ───────────────────────────────────────────┐" -ForegroundColor Yellow
        Write-Host "│ Session ID:        $($session.sessionId)" -ForegroundColor White
        Write-Host "│ Customer ID:       $($session.customerId)" -ForegroundColor White
        Write-Host "│ MSISDN:            $($session.msisdn)" -ForegroundColor White
        Write-Host "│ Called Number:     $($session.calledNumber)" -ForegroundColor White
        Write-Host "│ Service Type:      $($session.serviceType)" -ForegroundColor White
        Write-Host "│ Session State:     " -NoNewline
        if ($session.sessionState -eq "ACTIVE") {
            Write-Host "$($session.sessionState)" -ForegroundColor Green
        } else {
            Write-Host "$($session.sessionState)" -ForegroundColor Gray
        }
        Write-Host "└──────────────────────────────────────────────────────────────┘" -ForegroundColor Yellow
        Write-Host ""
        
        # Usage Tracking
        Write-Host "┌─ USAGE TRACKING ─────────────────────────────────────────────┐" -ForegroundColor Yellow
        Write-Host "│ Granted Units:     " -NoNewline; Write-Host ("{0,10}s" -f $session.grantedUnits) -ForegroundColor Cyan
        Write-Host "│ Consumed Units:    " -NoNewline; Write-Host ("{0,10}s" -f $session.consumedUnits) -ForegroundColor Green
        Write-Host "│ Remaining Units:   " -NoNewline; Write-Host ("{0,10}s" -f $session.remainingUnits) -ForegroundColor $(if($session.remainingUnits -lt 60){"Red"}else{"White"})
        Write-Host "│ Usage Percentage:  " -NoNewline; Write-Host ("{0,9:N2}%" -f $session.usagePercentage) -ForegroundColor $(if($session.usagePercentage -ge 80){"Red"}elseif($session.usagePercentage -ge 50){"Yellow"}else{"Green"})
        Write-Host "└──────────────────────────────────────────────────────────────┘" -ForegroundColor Yellow
        Write-Host ""
        
        # Financial Tracking
        Write-Host "┌─ FINANCIAL TRACKING ─────────────────────────────────────────┐" -ForegroundColor Yellow
        Write-Host "│ Reserved Amount:   " -NoNewline; Write-Host ("{0,10:N2}" -f $session.reservedAmount) -ForegroundColor Cyan
        Write-Host "│ Consumed Amount:   " -NoNewline; Write-Host ("{0,10:N2}" -f $session.consumedAmount) -ForegroundColor Green
        Write-Host "│ Total Charge:      " -NoNewline; Write-Host ("{0,10:N2}" -f $session.totalCharge) -ForegroundColor White
        Write-Host "│ Rate Per Minute:   " -NoNewline; Write-Host ("{0,10:N2}" -f $session.ratePerMinute) -ForegroundColor White
        Write-Host "│ Balance Type:      $($session.balanceTypeUsed)" -ForegroundColor White
        Write-Host "└──────────────────────────────────────────────────────────────┘" -ForegroundColor Yellow
        Write-Host ""
        
        # Rating Context
        Write-Host "┌─ RATING CONTEXT ─────────────────────────────────────────────┐" -ForegroundColor Yellow
        Write-Host "│ Rate Package ID:   $($session.ratePackageId)" -ForegroundColor White
        Write-Host "│ Destination Zone:  $($session.destinationZone)" -ForegroundColor White
        Write-Host "│ Time of Day:       $($session.timeOfDay)" -ForegroundColor White
        Write-Host "└──────────────────────────────────────────────────────────────┘" -ForegroundColor Yellow
        Write-Host ""
        
        # Reauth Tracking
        Write-Host "┌─ REAUTH TRACKING ────────────────────────────────────────────┐" -ForegroundColor Yellow
        Write-Host "│ Reauth Count:      " -NoNewline; Write-Host ("{0,10}" -f $session.reauthCount) -ForegroundColor $(if($session.reauthCount -gt 0){"Cyan"}else{"Gray"})
        if ($session.lastReauthAt) {
            Write-Host "│ Last Reauth At:    $($session.lastReauthAt)" -ForegroundColor White
        }
        Write-Host "└──────────────────────────────────────────────────────────────┘" -ForegroundColor Yellow
        Write-Host ""
        
        # Timestamps
        Write-Host "┌─ TIMESTAMPS ─────────────────────────────────────────────────┐" -ForegroundColor Yellow
        Write-Host "│ Start Time:        $($session.startTime)" -ForegroundColor White
        Write-Host "│ Last Update:       $($session.lastUpdateTime)" -ForegroundColor White
        if ($session.endTime) {
            Write-Host "│ End Time:          $($session.endTime)" -ForegroundColor Gray
        }
        if ($session.durationSeconds) {
            $minutes = [math]::Floor($session.durationSeconds / 60)
            $seconds = $session.durationSeconds % 60
            Write-Host "│ Duration:          ${minutes}m ${seconds}s" -ForegroundColor White
        }
        Write-Host "└──────────────────────────────────────────────────────────────┘" -ForegroundColor Yellow
        Write-Host ""
        
        # Event History
        if ($session.events -and $session.events.Count -gt 0) {
            Write-Host "┌─ EVENT HISTORY ──────────────────────────────────────────────┐" -ForegroundColor Yellow
            foreach ($event in $session.events) {
                $eventColor = switch ($event.eventType) {
                    "INITIAL" { "Green" }
                    "UPDATE" { "White" }
                    "REAUTH" { "Cyan" }
                    "RERATING" { "Magenta" }
                    "TERMINATE" { "Gray" }
                    default { "White" }
                }
                
                Write-Host "│" -ForegroundColor Yellow -NoNewline
                Write-Host " [$($event.eventType)]" -ForegroundColor $eventColor -NoNewline
                Write-Host " @ $($event.timestamp)" -ForegroundColor Gray
                
                if ($event.grantedUnits -gt 0) {
                    Write-Host "│   Granted: $($event.grantedUnits)s" -ForegroundColor White
                }
                if ($event.consumedUnits -gt 0) {
                    Write-Host "│   Consumed: $($event.consumedUnits)s" -ForegroundColor White
                }
                if ($event.reservedAmount -and $event.reservedAmount -gt 0) {
                    Write-Host "│   Reserved: $($event.reservedAmount)" -ForegroundColor White
                }
                if ($event.ratePerMinute) {
                    Write-Host "│   Rate: $($event.ratePerMinute)/min" -ForegroundColor White
                }
                if ($event.timeOfDay) {
                    Write-Host "│   Time of Day: $($event.timeOfDay)" -ForegroundColor White
                }
                if ($event.details) {
                    Write-Host "│   Details: $($event.details)" -ForegroundColor Gray
                }
                Write-Host "│" -ForegroundColor Yellow
            }
            Write-Host "└──────────────────────────────────────────────────────────────┘" -ForegroundColor Yellow
        }
        
        Write-Host ""
        Write-Host "Last Updated: $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')" -ForegroundColor Gray
        
    } catch {
        Write-Host "Error fetching session tracking: $_" -ForegroundColor Red
        Write-Host "Session ID: $SessionId not found or service unavailable" -ForegroundColor Yellow
    }
}

Show-SessionTracking
