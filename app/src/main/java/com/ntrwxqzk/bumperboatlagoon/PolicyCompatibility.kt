package com.ntrwxqzk.bumperboatlagoon

import com.ntrwxqzk.bumperboatlagoon.arrival.LaunchGateway

// Preserve the existing PrivacyNoticeActivity reference without duplicating its address.
internal val LaunchGateway.Companion.PRIVACY_POLICY_URL: String
    get() = POLICY_ADDRESS
