/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License. You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package goowee.elements.controls

import goowee.elements.core.PrettyPrinter
import grails.gorm.annotation.Entity
import grails.testing.gorm.DataTest
import org.hibernate.proxy.HibernateProxy
import org.hibernate.proxy.LazyInitializer
import spock.lang.Specification

class SelectOptionsSpec extends Specification implements DataTest {

    Class<?>[] getDomainClassesToMock() {
        [SelectOptionsCompany] as Class<?>[]
    }

    void 'uses the underlying domain class to pretty print proxy records'() {
        given:
        SelectOptionsCompany company = new SelectOptionsCompany(name: 'Acme').save(failOnError: true)
        LazyInitializer initializer = Stub() {
            getImplementation() >> company
        }
        NestedSelectOptionsCompanyProxy proxy = new NestedSelectOptionsCompanyProxy(
            id: company.id,
            name: company.name,
            lazyInitializer: initializer,
        )
        PrettyPrinter.register(SelectOptionsCompany, '${it.name}')

        when:
        List<Map<String, String>> options = Select.optionsFromRecordset(recordset: [proxy])

        then:
        options == [[value: company.id.toString(), label: 'Acme']]
    }
}

@Entity
class SelectOptionsCompany {
    String name
}

class NestedSelectOptionsCompanyProxy extends SelectOptionsCompanyProxy {
}

class SelectOptionsCompanyProxy extends SelectOptionsCompany implements HibernateProxy {
    LazyInitializer lazyInitializer

    @Override
    Object writeReplace() {
        return this
    }

    @Override
    LazyInitializer getHibernateLazyInitializer() {
        return lazyInitializer
    }
}
