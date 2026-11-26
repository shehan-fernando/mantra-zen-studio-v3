package com.mantramilestone.zen

import android.app.Application
import com.mantramilestone.zen.data.ZenPreferencesRepository
import com.mantramilestone.zen.zen.ZenPolicyController

class MantraZenApp : Application() {

    lateinit var preferencesRepository: ZenPreferencesRepository
        private set

    lateinit var zenPolicyController: ZenPolicyController
        private set

    override fun onCreate() {
        super.onCreate()
        preferencesRepository = ZenPreferencesRepository(applicationContext)
        zenPolicyController = ZenPolicyController(applicationContext, preferencesRepository)
    }
}
