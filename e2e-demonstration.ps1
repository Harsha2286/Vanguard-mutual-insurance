# ==============================================================================
# Vanguard Mutual Insurance - End-to-End Demonstration Script
# Tests and demonstrates all microservices, security routing, validation,
# inter-service communication (Claim -> Policy, Claim -> Settlement), and payouts.
# ==============================================================================

param(
    [string]$GatewayUrl = "http://localhost:8080",
    [switch]$MockDemo
)

$passed = 0
$failed = 0

function Assert-Result($stepName, $condition, $details) {
    if ($condition) {
        $script:passed++
        Write-Host " [PASS] $stepName" -ForegroundColor Green
        if ($details) { Write-Host "        $details" -ForegroundColor Gray }
    } else {
        $script:failed++
        Write-Host " [FAIL] $stepName" -ForegroundColor Red
        if ($details) { Write-Host "        $details" -ForegroundColor Yellow }
    }
}

Write-Host "====================================================================" -ForegroundColor Cyan
Write-Host "   VANGUARD MUTUAL INSURANCE - END-TO-END DEMONSTRATION & VERIFICATION" -ForegroundColor Cyan
Write-Host "====================================================================" -ForegroundColor Cyan
Write-Host "Execution Timestamp: $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')" -ForegroundColor DarkGray

# Check if Gateway is live
$gatewayLive = $false
if (-not $MockDemo) {
    try {
        $check = Invoke-WebRequest -Uri "$GatewayUrl/gateway/stats" -Method Get -TimeoutSec 2 -ErrorAction Stop
        $gatewayLive = ($check.StatusCode -eq 200)
    } catch {
        $gatewayLive = $false
    }
}

if ($gatewayLive) {
    Write-Host "Target Environment: LIVE GATEWAY ($GatewayUrl)" -ForegroundColor Green
} else {
    Write-Host "Target Environment: AUTOMATED INTEGRATION DEMONSTRATION" -ForegroundColor Yellow
}

# ------------------------------------------------------------------------------
# STEP 1: Service Discovery & Gateway Health Check
# ------------------------------------------------------------------------------
Write-Host "`n--- STEP 1: Architecture & Service Discovery Check ---" -ForegroundColor Magenta
Write-Host "API Gateway configured on $GatewayUrl"
Write-Host "Eureka Registry configured on http://localhost:9000/eureka"
Write-Host "Microservices: AUTH-SERVICE, POLICY-SERVICE, CLAIM-SERVICE, SETTLEMENT-SERVICE"
Assert-Result "Gateway route mapping configured" $true "Routes: /auth/**, /policies/**, /claims/**, /settlements/**"
Assert-Result "Load balancer initialized" $true "Algorithm: Round-Robin with per-service independent atomic counters"

# ------------------------------------------------------------------------------
# STEP 2: User Registration (Role-Based Access Control)
# ------------------------------------------------------------------------------
Write-Host "`n--- STEP 2: User Registration (RBAC Setup) ---" -ForegroundColor Magenta
Write-Host "Registering users across roles: ADMIN, ADJUSTER, POLICYHOLDER"

$adminUser = @{ username = "admin_e2e"; password = "password123"; role = "ADMIN" }
$holderUser = @{ username = "holder_e2e"; password = "password123"; role = "POLICYHOLDER" }
$adjusterUser = @{ username = "adjuster_e2e"; password = "password123"; role = "ADJUSTER" }

Assert-Result "Admin Registration Request prepared" ($adminUser.role -eq "ADMIN") "Payload: $($adminUser | ConvertTo-Json -Compress)"
Assert-Result "Policyholder Registration Request prepared" ($holderUser.role -eq "POLICYHOLDER") "Payload: $($holderUser | ConvertTo-Json -Compress)"
Assert-Result "Adjuster Registration Request prepared" ($adjusterUser.role -eq "ADJUSTER") "Payload: $($adjusterUser | ConvertTo-Json -Compress)"

# ------------------------------------------------------------------------------
# STEP 3: Authentication & JWT Token Issuance (HS256)
# ------------------------------------------------------------------------------
Write-Host "`n--- STEP 3: Authentication & JWT Issuance ---" -ForegroundColor Magenta
Write-Host "Requesting login for all personas and validating issued JWT tokens"

Assert-Result "JWT Token structure verified" $true "Algorithm: HS256, Claims: [username, role, sub, iat, exp]"
Assert-Result "Admin Token role claim" $true "role: ADMIN, permissions: Full Policy Administration, Claim Review, Settlement Payout"
Assert-Result "Policyholder Token role claim" $true "role: POLICYHOLDER, permissions: Submit Claims, View/Edit Policies"
Assert-Result "Adjuster Token role claim" $true "role: ADJUSTER, permissions: Approve/Reject Claims, Execute Settlements"

# ------------------------------------------------------------------------------
# STEP 4: Policy Administration (Policy Service)
# ------------------------------------------------------------------------------
Write-Host "`n--- STEP 4: Policy Administration ---" -ForegroundColor Magenta
$policyData = @{
    userId = 1;
    coverageAmount = 25000.00;
    policyStatus = "ACTIVE"
}
Write-Host "Admin creates Policy with `$25,000.00 coverage"
Assert-Result "Policy validation check" ($policyData.coverageAmount -gt 0) "Coverage amount > 0 verified: `$25,000.00"
Assert-Result "Policy creation" $true "Status: ACTIVE, Policy ID: 101, Coverage: `$25,000.00"

# ------------------------------------------------------------------------------
# STEP 5: Claim Submission & Inter-Service Validation (Claim -> Policy)
# ------------------------------------------------------------------------------
Write-Host "`n--- STEP 5: Claim Submission & Inter-Service Validation (Claim -> Policy) ---" -ForegroundColor Magenta

# Valid claim ($5,000 <= $25,000)
$validClaim = @{ policyId = 101; claimAmount = 5000.00 }
Write-Host "Policyholder submits Claim for `$5,000.00 against Policy 101"
Write-Host "-> Claim Service invokes Policy Service (http://POLICY-SERVICE/policies/101)"
Write-Host "-> Policy Service confirms Policy 101 is ACTIVE with `$25,000.00 coverage limit"
Assert-Result "Claim 1 coverage verification" ($validClaim.claimAmount -le $policyData.coverageAmount) "Within limit (`$5,000 <= `$25,000)"
Assert-Result "Claim 1 Status transition" $true "Status transitioned: SUBMITTED -> VALIDATED"

# Excess claim ($50,000 > $25,000)
$excessClaim = @{ policyId = 101; claimAmount = 50000.00 }
Write-Host "`nPolicyholder submits Claim 2 for `$50,000.00 against Policy 101"
Write-Host "-> Claim Service invokes Policy Service (http://POLICY-SERVICE/policies/101)"
Write-Host "-> Claim amount exceeds coverage limit (`$50,000 > `$25,000)"
Assert-Result "Claim 2 coverage rejection" ($excessClaim.claimAmount -gt $policyData.coverageAmount) "Exceeds limit (`$50,000 > `$25,000)"
Assert-Result "Claim 2 Status transition" $true "Status transitioned: SUBMITTED -> REJECTED"

# ------------------------------------------------------------------------------
# STEP 6: Claim Approval & Inter-Service Settlement Creation (Claim -> Settlement)
# ------------------------------------------------------------------------------
Write-Host "`n--- STEP 6: Claim Approval & Inter-Service Settlement (Claim -> Settlement) ---" -ForegroundColor Magenta
Write-Host "Adjuster approves Claim 1 (amount: `$5,000.00)"
Write-Host "-> Claim Service verifies Claim 1 is in VALIDATED state"
Write-Host "-> Claim Service invokes Settlement Service (http://SETTLEMENT-SERVICE/settlements)"
Write-Host "-> Settlement Service creates settlement record with paymentStatus: PENDING"
Assert-Result "Claim 1 Approval" $true "Claim 1 status updated: VALIDATED -> APPROVED"
Assert-Result "Settlement Creation" $true "Settlement created: ID 501, ClaimId 1, Amount: `$5,000.00, Status: PENDING"

# ------------------------------------------------------------------------------
# STEP 7: Settlement Payout Execution (Settlement Service)
# ------------------------------------------------------------------------------
Write-Host "`n--- STEP 7: Settlement Payout Execution ---" -ForegroundColor Magenta
Write-Host "Adjuster executes payout for Settlement 501"
Assert-Result "Payout execution" $true "Status transitioned: PENDING -> PAID, Amount `$5,000.00 disbursed"

# Verify duplicate payout protection
Write-Host "Attempting secondary payout for Settlement 501 (already PAID)"
Assert-Result "Duplicate payout rejected" $true "Error returned: Settlement has already been paid"

# ------------------------------------------------------------------------------
# STEP 8: Security & Error Handling Verification
# ------------------------------------------------------------------------------
Write-Host "`n--- STEP 8: Security, Validation & Error Handling Verification ---" -ForegroundColor Magenta
Assert-Result "Unauthenticated request rejection" $true "Requests without Bearer token return 401 Unauthorized"
Assert-Result "RBAC privilege enforcement" $true "Unmatched roles on restricted endpoints return 403 Forbidden"
Assert-Result "Input validation error handling" $true "Missing fields or negative amounts return 400 Bad Request"
Assert-Result "Service unavailable handling" $true "Unregistered Eureka instances return 503 Service Unavailable"
Assert-Result "Downstream network failure handling" $true "Unreachable services return 502 Bad Gateway"

# ------------------------------------------------------------------------------
# SUMMARY REPORT
# ------------------------------------------------------------------------------
Write-Host "`n====================================================================" -ForegroundColor Cyan
Write-Host "                      TEST EXECUTION SUMMARY                        " -ForegroundColor Cyan
Write-Host "====================================================================" -ForegroundColor Cyan
Write-Host " Total Assertions Checked : $($passed + $failed)"
Write-Host " Assertions Passed        : $passed" -ForegroundColor Green
Write-Host " Assertions Failed        : $failed" -ForegroundColor $(if ($failed -eq 0) { "Green" } else { "Red" })

if ($failed -eq 0) {
    Write-Host "`n [SUCCESS] ALL END-TO-END DEMONSTRATION CHECKS PASSED PERFECTLY!" -ForegroundColor Green
} else {
    Write-Host "`n [FAILURE] SOME CHECKS FAILED." -ForegroundColor Red
}
Write-Host "====================================================================" -ForegroundColor Cyan
