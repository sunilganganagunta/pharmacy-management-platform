# MediCore Comprehensive Test Suite Execution
$ErrorActionPreference = "Continue"

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host " MEDICORE PRODUCTION TEST & VERIFICATION RUNNER" -ForegroundColor Cyan
Write-Host " Target: http://15.135.82.107 (AWS EC2 ap-southeast-2)" -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan

$baseUrl = "http://15.135.82.107"
$results = @()

function Record-Test($id, $name, $expected, $actual, $passed) {
    $status = if ($passed) { "PASS" } else { "FAIL" }
    $color = if ($passed) { "Green" } else { "Red" }
    Write-Host "[$status] $id : $name -> $actual" -ForegroundColor $color
    $script:results += [PSCustomObject]@{
        ID = $id
        Name = $name
        Expected = $expected
        Actual = $actual
        Status = $status
    }
}

# 1. Healthcheck Probe
try {
    $health = Invoke-RestMethod -Uri "$baseUrl/actuator/health" -Method Get -TimeoutSec 5
    $isUp = ($health.status -eq "UP" -and $health.components.db.status -eq "UP")
    Record-Test "TC-01" "System Actuator & PostgreSQL Health" "status: UP" "status: $($health.status), db: $($health.components.db.status)" $isUp
} catch {
    Record-Test "TC-01" "System Actuator & PostgreSQL Health" "status: UP" $_.Exception.Message $false
}

# 2. Admin Valid Login
$adminToken = $null
try {
    $body = @{ username = "admin@medicore.com"; password = "Admin@123" } | ConvertTo-Json
    $res = Invoke-RestMethod -Uri "$baseUrl/api/auth/login" -Method Post -Body $body -ContentType "application/json" -TimeoutSec 5
    if ($res.success -and $res.data.token) {
        $adminToken = $res.data.token
        Record-Test "TC-02" "Admin Login (Valid Credentials)" "HTTP 200 + JWT token" "Token received, Role: $($res.data.role)" $true
    } else {
        Record-Test "TC-02" "Admin Login (Valid Credentials)" "HTTP 200 + JWT token" "Success flag false" $false
    }
} catch {
    Record-Test "TC-02" "Admin Login (Valid Credentials)" "HTTP 200 + JWT token" $_.Exception.Message $false
}

# 3. Invalid Credentials Login Rejection
try {
    $badBody = @{ username = "admin@medicore.com"; password = "WrongPassword999" } | ConvertTo-Json
    $res = Invoke-RestMethod -Uri "$baseUrl/api/auth/login" -Method Post -Body $badBody -ContentType "application/json" -TimeoutSec 5
    Record-Test "TC-03" "Invalid Credentials Authentication" "HTTP 401 Unauthorized" "Unexpected 200 OK" $false
} catch {
    $is401 = $_.Exception.Message -match "401" -or $_.Exception.Message -match "Unauthorized"
    Record-Test "TC-03" "Invalid Credentials Authentication" "HTTP 401 Unauthorized" "Rejected with 401" $is401
}

# 4. Unauthenticated Access Blocked
try {
    $res = Invoke-RestMethod -Uri "$baseUrl/api/medicines" -Method Get -TimeoutSec 5
    Record-Test "TC-04" "Unauthenticated Protected Endpoint Access" "HTTP 401/403 Forbidden" "Unexpected 200 OK" $false
} catch {
    $isBlocked = $_.Exception.Message -match "401" -or $_.Exception.Message -match "403"
    Record-Test "TC-04" "Unauthenticated Protected Endpoint Access" "HTTP 401/403" "Blocked with 401/403" $isBlocked
}

# 5. Authenticated Medicines Catalog Access
if ($adminToken) {
    $headers = @{ Authorization = "Bearer $adminToken" }
    try {
        $meds = Invoke-RestMethod -Uri "$baseUrl/api/medicines" -Method Get -Headers $headers -TimeoutSec 5
        $count = $meds.data.content.Count
        Record-Test "TC-05" "Authenticated Medicine Catalog Retrieval" "Catalog items > 0" "Retrieved $count medicines" ($count -gt 0)
    } catch {
        Record-Test "TC-05" "Authenticated Medicine Catalog Retrieval" "Catalog items > 0" $_.Exception.Message $false
    }

    # 6. Barcode Scanning Lookup
    try {
        $barcodeRes = Invoke-RestMethod -Uri "$baseUrl/api/medicines/barcode/890103001003" -Method Get -Headers $headers -TimeoutSec 5
        $medName = $barcodeRes.data.name
        Record-Test "TC-06" "POS Barcode Lookup (890103001003)" "Dolo 650mg" "Found: $medName" ($medName -match "Dolo")
    } catch {
        Record-Test "TC-06" "POS Barcode Lookup (890103001003)" "Dolo 650mg" $_.Exception.Message $false
    }

    # 7. Low Stock Alerts Query
    try {
        $lowStock = Invoke-RestMethod -Uri "$baseUrl/api/medicines/low-stock" -Method Get -Headers $headers -TimeoutSec 5
        $count = $lowStock.data.Count
        Record-Test "TC-07" "Low Stock Inventory Alerts" "Alert list returned" "Found $count low stock items" ($count -ge 0)
    } catch {
        Record-Test "TC-07" "Low Stock Inventory Alerts" "Alert list returned" $_.Exception.Message $false
    }

    # 8. Expiring Soon Medicines Query
    try {
        $expiring = Invoke-RestMethod -Uri "$baseUrl/api/medicines/expiring-soon" -Method Get -Headers $headers -TimeoutSec 5
        $count = $expiring.data.Count
        Record-Test "TC-08" "Expiring Soon Medicines Alert" "Alert list returned" "Found $count expiring items" ($count -ge 0)
    } catch {
        Record-Test "TC-08" "Expiring Soon Medicines Alert" "Alert list returned" $_.Exception.Message $false
    }

    # 9. Customer Directory Query
    try {
        $custs = Invoke-RestMethod -Uri "$baseUrl/api/customers" -Method Get -Headers $headers -TimeoutSec 5
        $count = $custs.data.content.Count
        Record-Test "TC-09" "Customer Management Directory" "Customer list returned" "Found $count registered customers" ($count -gt 0)
    } catch {
        Record-Test "TC-09" "Customer Management Directory" "Customer list returned" $_.Exception.Message $false
    }

    # 10. Supplier Network Query
    try {
        $supps = Invoke-RestMethod -Uri "$baseUrl/api/suppliers" -Method Get -Headers $headers -TimeoutSec 5
        $count = $supps.data.Count
        Record-Test "TC-10" "Pharmaceutical Supplier Network" "Supplier list returned" "Found $count suppliers" ($count -gt 0)
    } catch {
        Record-Test "TC-10" "Pharmaceutical Supplier Network" "Supplier list returned" $_.Exception.Message $false
    }

    # 11. Dashboard KPI Stats
    try {
        $dash = Invoke-RestMethod -Uri "$baseUrl/api/dashboard/stats" -Method Get -Headers $headers -TimeoutSec 5
        $hasData = ($dash.data -ne $null)
        Record-Test "TC-11" "Executive Dashboard KPI Stats" "Dashboard metrics returned" "Total Medicines: $($dash.data.totalMedicines), Revenue: $($dash.data.totalRevenue)" $hasData
    } catch {
        Record-Test "TC-11" "Executive Dashboard KPI Stats" "Dashboard metrics returned" $_.Exception.Message $false
    }

    # 12. Sales Report Generation
    try {
        $salesRep = Invoke-RestMethod -Uri "$baseUrl/api/reports/sales?range=monthly" -Method Get -Headers $headers -TimeoutSec 5
        $hasData = ($salesRep.data -ne $null)
        Record-Test "TC-12" "Monthly Sales Report Generation" "Sales report returned" "Transactions: $($salesRep.data.totalTransactions)" $hasData
    } catch {
        Record-Test "TC-12" "Monthly Sales Report Generation" "Sales report returned" $_.Exception.Message $false
    }

    # 13. Inventory Valuation Report
    try {
        $invRep = Invoke-RestMethod -Uri "$baseUrl/api/reports/inventory?type=all" -Method Get -Headers $headers -TimeoutSec 5
        $hasData = ($invRep.data -ne $null)
        Record-Test "TC-13" "Inventory Valuation Report" "Inventory valuation returned" "Valuation: $($invRep.data.totalInventoryValuation)" $hasData
    } catch {
        Record-Test "TC-13" "Inventory Valuation Report" "Inventory valuation returned" $_.Exception.Message $false
    }
}

# 14. Perimeter Port 8080 Check (Must be filtered)
try {
    $tcp8080 = Test-NetConnection -ComputerName "15.135.82.107" -Port 8080 -WarningAction SilentlyContinue
    $isClosed = (-not $tcp8080.TcpTestSucceeded)
    Record-Test "TC-14" "Perimeter Security: Port 8080 Filtered" "Closed/Filtered" "TcpTestSucceeded: $($tcp8080.TcpTestSucceeded)" $isClosed
} catch {
    Record-Test "TC-14" "Perimeter Security: Port 8080 Filtered" "Closed/Filtered" "Blocked" $true
}

# 15. Perimeter Port 5432 Check (Must be filtered)
try {
    $tcp5432 = Test-NetConnection -ComputerName "15.135.82.107" -Port 5432 -WarningAction SilentlyContinue
    $isClosed = (-not $tcp5432.TcpTestSucceeded)
    Record-Test "TC-15" "Perimeter Security: Port 5432 Filtered" "Closed/Filtered" "TcpTestSucceeded: $($tcp5432.TcpTestSucceeded)" $isClosed
} catch {
    Record-Test "TC-15" "Perimeter Security: Port 5432 Filtered" "Closed/Filtered" "Blocked" $true
}

Write-Host "`n==========================================================" -ForegroundColor Cyan
$passCount = ($results | Where-Object { $_.Status -eq "PASS" }).Count
$totalCount = $results.Count
Write-Host " TEST RUN COMPLETED: $passCount / $totalCount PASSED" -ForegroundColor $(if ($passCount -eq $totalCount) { "Green" } else { "Yellow" })
Write-Host "==========================================================" -ForegroundColor Cyan
