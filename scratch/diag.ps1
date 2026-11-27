$body = @{ username = 'admin@medicore.com'; password = 'Admin@123' } | ConvertTo-Json
$res = Invoke-RestMethod -Uri 'http://15.135.82.107/api/auth/login' -Method Post -Body $body -ContentType 'application/json'
$headers = @{ Authorization = "Bearer $($res.data.token)" }

Write-Host "Token obtained."
try {
    $cust = Invoke-RestMethod -Uri 'http://15.135.82.107/api/customers' -Headers $headers
    Write-Host "Customers Response type: $($cust.data.GetType().FullName)"
    Write-Host "Customers Count: $($cust.data.content.Count) / $($cust.data.Count)"
} catch {
    Write-Host "Customers Error: $($_.Exception.Message)"
}

try {
    $rep = Invoke-RestMethod -Uri 'http://15.135.82.107/api/reports/dashboard' -Headers $headers
    Write-Host "Reports Response:" ($rep | ConvertTo-Json -Depth 2)
} catch {
    Write-Host "Reports Error: $($_.Exception.Message)"
}
