package model

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import recstar.shared.generated.resources.Res
import ui.model.AppContext
import util.Log
import util.parseJson

actual suspend fun getLicenseReport(context: AppContext): LicenseReport? =
    withContext(Dispatchers.IO) {
        try {
            Res.readBytes("files/license-report.json").decodeToString().parseJson()
        } catch (e: Throwable) {
            Log.e(e)
            null
        }
    }
