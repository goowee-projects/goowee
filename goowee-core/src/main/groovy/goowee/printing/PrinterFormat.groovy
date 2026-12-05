/*
 * Copyright 2026 the original author or authors.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package goowee.printing


import groovy.transform.CompileStatic

import java.awt.print.PageFormat

/**
 * @author Gianluca Sartori
 * @author Francesco Piceghello
 */
@CompileStatic
class PrinterFormat {

    static final Float DEFAULT_WIDTH = 210
    static final Float DEFAULT_HEIGHT = 297
    static final Float DEFAULT_LEFT = 0
    static final Float DEFAULT_TOP = 0
    static final Integer DEFAULT_ROTATION = 0
    static final Integer DEFAULT_ORIENTATION = PageFormat.PORTRAIT

}
