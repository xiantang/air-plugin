package com.github.xiantang.airplugin.action

import com.github.xiantang.airplugin.http.Client
import com.intellij.execution.ExecutionException
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.application.EDT
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.util.UserDataHolderBase
import com.intellij.xdebugger.attach.LocalAttachHost
import com.intellij.xdebugger.attach.XAttachDebuggerProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class AirAttachToProcessAction : DumbAwareAction() {
    override fun getActionUpdateThread() = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        val project = e.project
        e.presentation.isEnabled = project != null
        e.presentation.text = if (project?.getServiceIfCreated(AirMonitor::class.java)?.active == true) {
            "Stop Monitoring Air"
        } else {
            "Attach to Air"
        }
    }

    override fun actionPerformed(e: AnActionEvent) {
        e.project?.service<AirMonitor>()?.toggle()
    }
}

@Service(Service.Level.PROJECT)
internal class AirMonitor(private val project: Project, private val scope: CoroutineScope) {
    @Volatile private var monitor: Job? = null
    val active get() = monitor?.isActive == true

    fun toggle() {
        val current = monitor
        if (current != null && current.isActive) {
            current.cancel()
            return
        }
        monitor = scope.launch(Dispatchers.IO) {
            try {
                watch()
            } catch (e: IOException) {
                showError("Check the Air status endpoint at http://localhost:6788. ${e.message}")
            } catch (e: ExecutionException) {
                showError(e.message ?: "Could not attach the debugger.")
            }
        }
    }

    private suspend fun showError(message: String) = withContext(Dispatchers.EDT) {
        Messages.showErrorDialog(project, message, "Attach to Air")
    }

    private suspend fun watch() {
        val client = Client()
        var attachedPid: Int? = null
        while (true) {
            val status = client.getAirStatus()
            if (status.state == "dead") return
            if (status.state == "running") {
                val host = LocalAttachHost.INSTANCE
                val context = UserDataHolderBase()
                val providers = mutableListOf<XAttachDebuggerProvider>()
                XAttachDebuggerProvider.EP.processWithPluginDescriptor { provider, plugin ->
                    if (plugin.pluginId.idString == "org.jetbrains.plugins.go" && provider.isAttachHostApplicable(host)) {
                        providers.add(provider)
                    }
                }
                for (process in host.getProcessList()) {
                    if (process.pid == attachedPid) continue
                    val parent = if (process.parentPid > 0) process.parentPid else {
                        ProcessHandle.of(process.pid.toLong()).flatMap { it.parent() }.orElse(null)?.pid()?.toInt()
                    }
                    if (parent != status.pid) continue
                    val debugger = providers.firstNotNullOfOrNull {
                        it.getAvailableDebuggers(project, host, process, context).firstOrNull()
                    } ?: continue
                    withContext(Dispatchers.EDT) {
                        debugger.attachDebugSession(project, host, process)
                    }
                    attachedPid = process.pid
                    if (client.postAirStatus().state == "dead") return
                    break
                }
            }
            delay(2000)
        }
    }
}
