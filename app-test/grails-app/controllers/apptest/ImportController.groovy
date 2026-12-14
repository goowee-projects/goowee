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
package apptest

import goowee.commons.utils.ImportUtils
import goowee.elements.ElementsController
import goowee.elements.contents.ContentTable
import goowee.tenant.TenantService

class ImportController implements ElementsController {

    TenantService tenantService

    private List<String> importColumns = [
            "id_utente",
            "nome_utente",
            "codice_cliente",
            "tipo_utente",
            "tipo_prezzo",
            "password",
            "email",
            "attivo",
            "contratto",
            "privacy",
            "prezziario",
            "ts_ultimo_login",
            "ts_creazione",
            "ts_newpassword",
            "newpassword",
            "new_password_key",
            "ragione_sociale",
            "piva",
            "cf",
            "nome",
            "cognome",
            "indirizzo",
            "citta",
            "cap",
            "provincia",
            "stato",
            "nazione",
            "sp_nome",
            "sp_cognome",
            "sp_indirizzo",
            "sp_citta",
            "sp_cap",
            "sp_provincia",
            "sp_stato",
            "telefono",
            "cellulare",
            "fax",
            "spese_sotto_soglia",
            "spese_soglia",
            "spese_oltre_aliquota",
            "spese_imballo",
            "id_pagamento",
            "pagamento",
            "sconto_cassa",
            "attiva_sconto_cartone",
            "sconto_cartone",
            "sconto1",
            "sconto2",
            "minimo_ordine",
            "conosciuto",
            "gia_cliente",
            "prezzo_visibile",
            "paginator",
            "selezioni",
            "moltiplicatore",
            "flag_moltiplicatore",
            "flag_prezzo",
            "provincia_ita",
    ]

    def index() {
        def c = createContent(ContentTable)
        c.header.text = 'CSV File'
        c.header.removeNextButton()
        c.header.addNextButton(
                action: 'importExcel',
                text: 'Import EXCEL',
                icon: 'fa-file-excel',
        )
        c.table.with {
            rowStriped = true
            columns = importColumns
            rowActions = false
        }

        String filename = tenantService.currentTenantPrivateDir + "import/account.csv"
        List<Map> rs = []
        Map importProperties = [
                delimiter: ';',
                quote    : '"',
                startAt  : 2,
                stopAt   : 21,
        ]
        ImportUtils.fromCsv(filename, importColumns, importProperties) { Map row ->
            rs.add(row)
            return true
        }

        c.table.body = rs

        display content: c
    }

    def importExcel() {
        def c = createContent(ContentTable)
        c.header.text = 'EXCEL File'
        c.header.addNextButton(
                action: 'index',
                text: 'Import CSV',
                icon: 'fa-file',
        )
        c.table.with {
            columns = importColumns
            rowActions = false
        }

        String filename = tenantService.currentTenantPrivateDir + "import/account.xlsx"
        List<Map> rs = []
        Map importProperties = [
                startAt: 2,
                stopAt : 21,
        ]
        ImportUtils.fromExcel(filename, importColumns, importProperties) { Map row ->
            rs.add(row)
            return true
        }

        c.table.body = rs

        display content: c
    }

}
