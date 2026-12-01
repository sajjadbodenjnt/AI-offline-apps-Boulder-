package com.droidforge.ai

import android.app.Application
import com.droidforge.ai.core.ai.LlamaEngine
import com.droidforge.ai.core.common.AppLogger
import com.droidforge.ai.core.engine.ApkInstaller
import com.droidforge.ai.core.engine.EnginePackageInstaller
import com.droidforge.ai.core.engine.OfflineBuildEngine
import com.droidforge.ai.core.model.ModelRepository
import com.droidforge.ai.core.project.ProjectManager
import java.io.File

class DroidForgeApp : Application() {

    lateinit var projectManager: ProjectManager
        private set
    lateinit var modelRepository: ModelRepository
        private set
    lateinit var llamaEngine: LlamaEngine
        private set
    lateinit var engineInstaller: EnginePackageInstaller
        private set
    lateinit var buildEngine: OfflineBuildEngine
        private set
    lateinit var apkInstaller: ApkInstaller
        private set

    override fun onCreate() {
        super.onCreate()
        AppLogger.init(File(filesDir, "logs"))
        AppLogger.info("DroidForgeApp", "Initializing DroidForgeAI offline workspace")

        val projectsDir = File(filesDir, "projects").apply { mkdirs() }
        val outputsDir = File(filesDir, "outputs").apply { mkdirs() }

        projectManager = ProjectManager(projectsDir)
        modelRepository = ModelRepository(this)
        llamaEngine = LlamaEngine(this)
        engineInstaller = EnginePackageInstaller(this, filesDir)
        buildEngine = OfflineBuildEngine(
            context = this,
            engineRoot = engineInstaller.activeEngineDir,
            outputsRoot = outputsDir,
            projectManager = projectManager
        )
        apkInstaller = ApkInstaller(this)
    }

    override fun onTerminate() {
        llamaEngine.close()
        apkInstaller.release()
        super.onTerminate()
    }
}
