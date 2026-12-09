package com.boxtap.app.di

import com.boxtap.app.domain.repository.PickupRepository
import com.boxtap.app.domain.system.SystemActions

interface BoxTapAppGraph {
    val repository: PickupRepository
    val systemActions: SystemActions
}

interface BoxTapGraphProvider {
    val appGraph: BoxTapAppGraph
}
