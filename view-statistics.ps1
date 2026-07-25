# OCS Statistics Dashboard
# Usage: .\view-statistics.ps1

$API_URL = "http://localhost:8080/api/statistics"

function Show-Statistics {
    try {
        $stats = Invoke-RestMethod -Uri $API_URL -Method Get
        
        Clear-Host
        Write-Host "═══════════════════════════════════════════════════════════════" -ForegroundColor Cyan
        Write-Host "           OCS CCR FLOW STATISTICS DASHBOARD" -ForegroundColor Cyan
        Write-Host "═══════════════════════════════════════════════════════════════" -ForegroundColor Cyan
        Write-Host ""
        
        # CCR-Initial Statistics
        Write-Host "┌─ CCR-INITIAL EVENTS ─────────────────────────────────────────┐" -ForegroundColor Yellow
        Write-Host "│ Total Requests:    " -NoNewline; Write-Host ("{0,10}" -f $stats.totalInitialRequests) -ForegroundColor White
        Write-Host "│ Successful:        " -NoNewline; Write-Host ("{0,10}" -f $stats.successfulInitialRequests) -ForegroundColor Green
        Write-Host "│ Failed:            " -NoNewline; Write-Host ("{0,10}" -f $stats.failedInitialRequests) -ForegroundColor Red
        if ($stats.totalInitialRequests -gt 0) {
            $successRate = [math]::Round(($stats.successfulInitialRequests / $stats.totalInitialRequests) * 100, 2)
            Write-Host "│ Success Rate:      " -NoNewline; Write-Host ("{0,9}%" -f $successRate) -ForegroundColor $(if($successRate -ge 95){"Green"}else{"Yellow"})
        }
        Write-Host "└──────────────────────────────────────────────────────────────┘" -ForegroundColor Yellow
        Write-Host ""
        
        # CCR-Update Statistics
        Write-Host "┌─ CCR-UPDATE EVENTS ──────────────────────────────────────────┐" -ForegroundColor Yellow
        Write-Host "│ Total Requests:    " -NoNewline; Write-Host ("{0,10}" -f $stats.totalUpdateRequests) -ForegroundColor White
        Write-Host "│ Successful:        " -NoNewline; Write-Host ("{0,10}" -f $stats.successfulUpdateRequests) -ForegroundColor Green
        Write-Host "│ Failed:            " -NoNewline; Write-Host ("{0,10}" -f $stats.failedUpdateRequests) -ForegroundColor Red
        Write-Host "│ Reauth Triggered:  " -NoNewline; Write-Host ("{0,10}" -f $stats.reauthTriggered) -ForegroundColor Cyan
        Write-Host "│ Rerating Triggered:" -NoNewline; Write-Host ("{0,10}" -f $stats.reratingTriggered) -ForegroundColor Magenta
        if ($stats.totalUpdateRequests -gt 0) {
            $reauthRate = [math]::Round(($stats.reauthTriggered / $stats.totalUpdateRequests) * 100, 2)
            Write-Host "│ Reauth Rate:       " -NoNewline; Write-Host ("{0,9}%" -f $reauthRate) -ForegroundColor Cyan
        }
        Write-Host "└──────────────────────────────────────────────────────────────┘" -ForegroundColor Yellow
        Write-Host ""
        
        # CCR-Terminate Statistics
        Write-Host "┌─ CCR-TERMINATE EVENTS ───────────────────────────────────────┐" -ForegroundColor Yellow
        Write-Host "│ Total Requests:    " -NoNewline; Write-Host ("{0,10}" -f $stats.totalTerminateRequests) -ForegroundColor White
        Write-Host "│ Successful:        " -NoNewline; Write-Host ("{0,10}" -f $stats.successfulTerminateRequests) -ForegroundColor Green
        Write-Host "│ Failed:            " -NoNewline; Write-Host ("{0,10}" -f $stats.failedTerminateRequests) -ForegroundColor Red
        Write-Host "└──────────────────────────────────────────────────────────────┘" -ForegroundColor Yellow
        Write-Host ""
        
        # Session Statistics
        Write-Host "┌─ SESSION STATISTICS ─────────────────────────────────────────┐" -ForegroundColor Yellow
        Write-Host "│ Active Sessions:   " -NoNewline; Write-Host ("{0,10}" -f $stats.activeSessions) -ForegroundColor Green
        Write-Host "│ Terminated:        " -NoNewline; Write-Host ("{0,10}" -f $stats.terminatedSessions) -ForegroundColor Gray
        Write-Host "│ Total Sessions:    " -NoNewline; Write-Host ("{0,10}" -f $stats.totalSessions) -ForegroundColor White
        Write-Host "└──────────────────────────────────────────────────────────────┘" -ForegroundColor Yellow
        Write-Host ""
        
        # Financial Statistics
        Write-Host "┌─ FINANCIAL STATISTICS ───────────────────────────────────────┐" -ForegroundColor Yellow
        Write-Host "│ Total Reserved:    " -NoNewline; Write-Host ("{0,10:N2}" -f $stats.totalReservedAmount) -ForegroundColor Cyan
        Write-Host "│ Total Consumed:    " -NoNewline; Write-Host ("{0,10:N2}" -f $stats.totalConsumedAmount) -ForegroundColor Green
        Write-Host "│ Total Charges:     " -NoNewline; Write-Host ("{0,10:N2}" -f $stats.totalCharges) -ForegroundColor White
        if ($stats.totalReservedAmount -gt 0) {
            $efficiency = [math]::Round(($stats.totalConsumedAmount / $stats.totalReservedAmount) * 100, 2)
            Write-Host "│ Efficiency:        " -NoNewline; Write-Host ("{0,9}%" -f $efficiency) -ForegroundColor $(if($efficiency -ge 80){"Green"}else{"Yellow"})
        }
        Write-Host "└──────────────────────────────────────────────────────────────┘" -ForegroundColor Yellow
        Write-Host ""
        
        # Usage Statistics
        Write-Host "┌─ USAGE STATISTICS ───────────────────────────────────────────┐" -ForegroundColor Yellow
        Write-Host "│ Total Granted:     " -NoNewline; Write-Host ("{0,10}s" -f $stats.totalGrantedUnits) -ForegroundColor Cyan
        Write-Host "│ Total Consumed:    " -NoNewline; Write-Host ("{0,10}s" -f $stats.totalConsumedUnits) -ForegroundColor Green
        Write-Host "│ Avg Call Duration: " -NoNewline; Write-Host ("{0,10:N2}s" -f $stats.averageCallDuration) -ForegroundColor White
        if ($stats.totalGrantedUnits -gt 0) {
            $utilization = [math]::Round(($stats.totalConsumedUnits / $stats.totalGrantedUnits) * 100, 2)
            Write-Host "│ Utilization:       " -NoNewline; Write-Host ("{0,9}%" -f $utilization) -ForegroundColor $(if($utilization -ge 70){"Green"}else{"Yellow"})
        }
        Write-Host "└──────────────────────────────────────────────────────────────┘" -ForegroundColor Yellow
        Write-Host ""
        
        # Error Statistics
        Write-Host "┌─ ERROR STATISTICS ───────────────────────────────────────────┐" -ForegroundColor Yellow
        Write-Host "│ Insufficient Balance:" -NoNewline; Write-Host ("{0,8}" -f $stats.insufficientBalanceErrors) -ForegroundColor $(if($stats.insufficientBalanceErrors -gt 0){"Red"}else{"Green"})
        Write-Host "│ Subscriber Not Found:" -NoNewline; Write-Host ("{0,8}" -f $stats.subscriberNotFoundErrors) -ForegroundColor $(if($stats.subscriberNotFoundErrors -gt 0){"Red"}else{"Green"})
        Write-Host "│ Plan Not Found:      " -NoNewline; Write-Host ("{0,8}" -f $stats.planNotFoundErrors) -ForegroundColor $(if($stats.planNotFoundErrors -gt 0){"Red"}else{"Green"})
        Write-Host "│ Internal Errors:     " -NoNewline; Write-Host ("{0,8}" -f $stats.internalErrors) -ForegroundColor $(if($stats.internalErrors -gt 0){"Red"}else{"Green"})
        Write-Host "└──────────────────────────────────────────────────────────────┘" -ForegroundColor Yellow
        Write-Host ""
        
        Write-Host "Last Updated: $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')" -ForegroundColor Gray
        Write-Host ""
        Write-Host "Press Ctrl+C to exit | Refreshing every 3 seconds..." -ForegroundColor Gray
        
    } catch {
        Write-Host "Error fetching statistics: $_" -ForegroundColor Red
        Write-Host "Make sure the OCS service is running on $API_URL" -ForegroundColor Yellow
    }
}

# Main loop
Write-Host "Starting OCS Statistics Dashboard..." -ForegroundColor Green
Write-Host "Connecting to $API_URL" -ForegroundColor Gray
Write-Host ""

while ($true) {
    Show-Statistics
    Start-Sleep -Seconds 3
}
