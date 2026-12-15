/*
 * Copyright 2021 the original author or authors.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package goowee.application

import goowee.commons.utils.hardware.HardwareInfo
import goowee.commons.utils.hardware.HardwareUtils
import goowee.elements.WebRequestAware
import goowee.utils.EnvUtils
import grails.core.GrailsApplication
import grails.plugins.GrailsPluginManager
import groovy.transform.CompileStatic
import jakarta.inject.Inject
import jakarta.servlet.ServletContext

import java.lang.management.ManagementFactory
import java.time.Duration

/**
 * Collects application, runtime, operating system, and hardware information for display.
 *
 * @author Gianluca Sartori
 */

@CompileStatic
class SystemInfoService implements WebRequestAware {

    @Inject
    GrailsPluginManager grailsPluginManager

    GrailsApplication grailsApplication
    ServletContext servletContext

    /**
     * Builds a map of application, server, JVM, operating system, and hardware details.
     * Intended for internal use.
     *
     * @return system information keyed by display field name
     */
    Map getInfo() {
        HardwareInfo hw = HardwareUtils.getInfo()
        File hwHD = File.listRoots()[0]
        String jvmGC = ManagementFactory.getGarbageCollectorMXBeans().collect { it.name }.join(", ")
        Double jvmHeapFree = Runtime.getRuntime().freeMemory() / Math.pow(1024, 2)
        Double jvmHeapMax = Runtime.getRuntime().maxMemory() / Math.pow(1024, 2)
        Double jvmHeapUsed = (Runtime.getRuntime().maxMemory() - Runtime.getRuntime().freeMemory()) / Math.pow(1024, 2)
        Duration uptime = Duration.ofMillis(ManagementFactory.runtimeMXBean.uptime)

        List gpuList = []
        for (gpu in hw.gpus) {
            gpuList << "[${gpu.index}] ${gpu.model} (" + (gpu.cores ? "${gpu.cores} cores" : "${ramToGb(gpu.vram)} GB") + ")"
        }

        return [
            environment         : message('default.env.' + EnvUtils.currentEnvironment),
            browser             : request.getHeader("User-Agent"),

            applicationName     : grailsApplication.config.getProperty('info.app.name', String) as String,
            applicationPath     : servletContext.getRealPath('/'),
            applicationVersion  : grailsApplication.config.getProperty('info.app.version', String) as String,

            gooweeVersion       : gooweeVersion,
            grailsVersion       : grailsApplication.config.getProperty('info.app.grailsVersion', String) as String,
            groovyVersion       : GroovySystem.getVersion(),

            serverVirtualThreads: Thread.currentThread().isVirtual() ? 'Enabled' : 'Disabled',
            serverVersion       : servletContext.getServerInfo(),

            jvmUptime           : "${uptime.toDays()}d ${uptime.toHoursPart()}h ${uptime.toMinutesPart()}m ${uptime.toSecondsPart()}s",
            jvmHeapMax          : "${Math.round(jvmHeapMax)} MB",
            jvmHeapUsed         : "${Math.round(jvmHeapUsed)} MB",
            jvmHeapFree         : "${Math.round(jvmHeapFree)} MB",
            jvmGC               : jvmGC,
            jvmPath             : System.getProperty('java.home'),
            jvmVersion          : System.getProperty('java.version') + ' ' + System.getProperty('java.vendor'),

            osVersion           : System.getProperty('os.name') + ' ' + System.getProperty('os.version'),

            hardwareHD          : "${Math.round(hwHD.totalSpace / 1_000_000_000d)} GB (${Math.round(hwHD.totalSpace / (1024d * 1024d * 1024d))} GiB)",
            hardwareRAM         : "${ramToGb(hw.ram)} GB",
            hardwareGPU         : gpuList.join(', '),
            hardwareCPU         : "${hw.cpu.model} (${hw.cpu.physicalCores} cores, ${hw.cpu.architecture})",
        ]
    }

    /**
     * Returns the version of the Goowee plugin installed in the application.
     *
     * @return plugin version, or {@code null} if the plugin is not registered
     */
    String getGooweeVersion() {
        return (grailsPluginManager.allPlugins.find { it.name == "goowee" })?.version
    }

    /**
     * Converts a memory size in bytes to gigabytes, rounding up to the next whole number.
     *
     * @param ram memory size in bytes
     * @return memory size in gibibytes rounded up to a whole number
     */
    Long ramToGb(Long ram) {
        return Math.ceil(ram / Math.pow(1024, 3) as Double) as Long
    }

}
