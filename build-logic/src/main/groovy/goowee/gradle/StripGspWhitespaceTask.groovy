/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package goowee.gradle

import groovy.transform.CompileStatic
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

import java.nio.charset.StandardCharsets
import java.nio.file.Files

@CompileStatic
abstract class StripGspWhitespaceTask extends DefaultTask {

    @Internal
    abstract DirectoryProperty getSourceDirectory()

    @InputFiles
    @PathSensitive(PathSensitivity.RELATIVE)
    abstract ConfigurableFileCollection getSourceFiles()

    @OutputDirectory
    abstract DirectoryProperty getDestinationDirectory()

    @TaskAction
    void stripWhitespace() {
        File sourceRoot = sourceDirectory.getAsFile().get()
        File destinationRoot = destinationDirectory.getAsFile().get()
        project.delete(destinationRoot)
        destinationRoot.mkdirs()

        if (sourceRoot.isDirectory()) {
            List<File> sourceFiles = []
            collectGspFiles(sourceRoot, sourceFiles)
            for (File sourceFile : sourceFiles) {
                File destinationFile = new File(destinationRoot, sourceRoot.toPath().relativize(sourceFile.toPath()).toString())
                destinationFile.parentFile.mkdirs()
                String source = Files.readString(sourceFile.toPath(), StandardCharsets.UTF_8)
                Files.writeString(destinationFile.toPath(), GspWhitespaceProcessor.strip(source), StandardCharsets.UTF_8)
            }
        }
    }

    private void collectGspFiles(File directory, List<File> result) {
        File[] children = directory.listFiles()
        if (children == null) {
            return
        }

        for (File child : children) {
            if (child.isDirectory()) {
                collectGspFiles(child, result)
            } else if (child.name.endsWith('.gsp')) {
                result.add(child)
            }
        }
    }

}
