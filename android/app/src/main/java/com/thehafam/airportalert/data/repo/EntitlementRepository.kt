package com.thehafam.airportalert.data.repo

import com.thehafam.airportalert.di.AppScope
import com.thehafam.airportalert.model.Entitlement
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton

/** 유료 기능 게이팅의 유일한 판단 지점. pro는 서버(결제검증)만 기록 → 클라이언트는 읽기만. */
@Singleton
class EntitlementRepository @Inject constructor(
    users: UserRepository,
    @AppScope scope: CoroutineScope,
) {
    val entitlement: StateFlow<Entitlement> = users.user
        .map { Entitlement(isPro = it?.pro == true) }
        .stateIn(scope, SharingStarted.Eagerly, Entitlement(isPro = false))

    fun current(): Entitlement = entitlement.value
}
