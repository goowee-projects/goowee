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
package goowee.types

import goowee.tenant.TenantPropertyService
import groovy.transform.CompileStatic

/**
 * Lists and configures the quantity units enabled for the current tenant.
 *
 * @author Gianluca Sartori
 */

@CompileStatic
class QuantityService {

    TenantPropertyService tenantPropertyService

    /**
     * Returns a slice of the supplied unit list, or of all quantity units when no list is supplied.
     * A maximum of zero means that all remaining units are returned.
     *
     * @param offset zero-based index of the first unit to include
     * @param max maximum number of units to return, or zero for no limit
     * @param unitList source units, or {@code null} to use all quantity units
     * @return selected unit names
     */
    List<String> listUnitByOffset(Integer offset = 0, Integer max = 0, List<String> unitList = null) {
        if (!unitList) unitList = QuantityUnit.values()*.name()

        List<String> results = []
        def i = 0
        for (unit in unitList) {
            if (i >= offset && (max == 0 || i < offset + max)) {
                results.add(unit)
            }
            i++
        }
        return results
    }

    /**
     * Lists enabled units from the selected categories.
     *
     * @param unit include general quantity units
     * @param mass include mass units
     * @param length include length units
     * @param area include area units
     * @param volume include volume units
     * @param volumeLitre include litre-based volume units
     * @param time include time units
     * @param power include power units
     * @param energy include energy units
     * @return enabled unit names from the selected categories
     */
    List<String> listAllUnits(Boolean unit = true, Boolean mass = true, Boolean length = true, Boolean area = true, Boolean volume = true, Boolean volumeLitre = true, Boolean time = true, Boolean power = true, Boolean energy = true) {
        List<String> results = []
        if (unit) results.addAll(listUnit())
        if (mass) results.addAll(listUnitMass())
        if (length) results.addAll(listUnitLength())
        if (area) results.addAll(listUnitArea())
        if (volume) results.addAll(listUnitVolume())
        if (volumeLitre) results.addAll(listUnitVolumeLitre())
        if (time) results.addAll(listUnitTime())
        if (power) results.addAll(listUnitPower())
        if (energy) results.addAll(listUnitEnergy())
        return results
    }

    /**
     * Returns the tenant-configured general quantity units.
     *
     * @return enabled general unit names, or an empty list if none are configured
     */
    List<String> listUnit() {
        String units = tenantPropertyService.getString('UNIT')
        if (units) {
            return units.split(',') as List<String>
        } else {
            return []
        }
    }

    /**
     * Enables the specified general quantity units for the current tenant.
     *
     * @param units general quantity units to enable
     */
    void enableUnit(QuantityUnit... units) {
        enableUnit(units as String[])
    }

    /**
     * Enables the specified general quantity units for the current tenant.
     *
     * @param units general quantity unit names to enable
     */
    void enableUnit(List<String> units) {
        enableUnit(units as String[])
    }

    /**
     * Enables the specified general quantity units for the current tenant.
     *
     * @param units general quantity unit names to enable
     */
    void enableUnit(String... units) {
        tenantPropertyService.setString('UNIT', units.join(','))
    }

    /**
     * Returns the tenant-configured mass units.
     *
     * @return enabled mass unit names, or an empty list if none are configured
     */
    List<String> listUnitMass() {
        String units = tenantPropertyService.getString('UNIT_MASS')
        if (units) {
            return units.split(',') as List<String>
        } else {
            return []
        }
    }

    /**
     * Enables the specified mass units for the current tenant.
     *
     * @param units mass units to enable
     */
    void enableUnitMass(QuantityUnit... units) {
        enableUnitMass(units as String[])
    }

    /**
     * Enables the specified mass units for the current tenant.
     *
     * @param units mass unit names to enable
     */
    void enableUnitMass(List<String> units) {
        enableUnitMass(units as String[])
    }

    /**
     * Enables the specified mass units for the current tenant.
     *
     * @param units mass unit names to enable
     */
    void enableUnitMass(String... units) {
        tenantPropertyService.setString('UNIT_MASS', units.join(','))
    }

    /**
     * Returns the tenant-configured length units.
     *
     * @return enabled length unit names, or an empty list if none are configured
     */
    List<String> listUnitLength() {
        String units = tenantPropertyService.getString('UNIT_LENGTH')
        if (units) {
            return units.split(',') as List<String>
        } else {
            return []
        }
    }

    /**
     * Enables the specified length units for the current tenant.
     *
     * @param units length units to enable
     */
    void enableUnitLength(QuantityUnit... units) {
        enableUnitLength(units as String[])
    }

    /**
     * Enables the specified length units for the current tenant.
     *
     * @param units length unit names to enable
     */
    void enableUnitLength(List<String> units) {
        enableUnitLength(units as String[])
    }

    /**
     * Enables the specified length units for the current tenant.
     *
     * @param units length unit names to enable
     */
    void enableUnitLength(String... units) {
        tenantPropertyService.setString('UNIT_LENGTH', units.join(','))
    }

    /**
     * Returns the tenant-configured area units.
     *
     * @return enabled area unit names, or an empty list if none are configured
     */
    List<String> listUnitArea() {
        String units = tenantPropertyService.getString('UNIT_AREA')
        if (units) {
            return units.split(',') as List<String>
        } else {
            return []
        }
    }

    /**
     * Enables the specified area units for the current tenant.
     *
     * @param units area units to enable
     */
    void enableUnitArea(QuantityUnit... units) {
        enableUnitArea(units as String[])
    }

    /**
     * Enables the specified area units for the current tenant.
     *
     * @param units area unit names to enable
     */
    void enableUnitArea(List<String> units) {
        enableUnitArea(units as String[])
    }

    /**
     * Enables the specified area units for the current tenant.
     *
     * @param units area unit names to enable
     */
    void enableUnitArea(String... units) {
        tenantPropertyService.setString('UNIT_AREA', units.join(','))
    }

    /**
     * Returns the tenant-configured volume units.
     *
     * @return enabled volume unit names, or an empty list if none are configured
     */
    List<String> listUnitVolume() {
        String units = tenantPropertyService.getString('UNIT_VOLUME')
        if (units) {
            return units.split(',') as List<String>
        } else {
            return []
        }
    }

    /**
     * Enables the specified volume units for the current tenant.
     *
     * @param units volume units to enable
     */
    void enableUnitVolume(QuantityUnit... units) {
        enableUnitVolume(units as String[])
    }

    /**
     * Enables the specified volume units for the current tenant.
     *
     * @param units volume unit names to enable
     */
    void enableUnitVolume(List<String> units) {
        enableUnitVolume(units as String[])
    }

    /**
     * Enables the specified volume units for the current tenant.
     *
     * @param units volume unit names to enable
     */
    void enableUnitVolume(String... units) {
        tenantPropertyService.setString('UNIT_VOLUME', units.join(','))
    }

    /**
     * Returns the tenant-configured litre-based volume units.
     *
     * @return enabled litre-based volume unit names, or an empty list if none are configured
     */
    List<String> listUnitVolumeLitre() {
        String units = tenantPropertyService.getString('UNIT_LITRE')
        if (units) {
            return units.split(',') as List<String>
        } else {
            return []
        }
    }

    /**
     * Enables the specified litre-based volume units for the current tenant.
     *
     * @param units litre-based volume units to enable
     */
    void enableUnitVolumeLitre(QuantityUnit... units) {
        enableUnitVolumeLitre(units as String[])
    }

    /**
     * Enables the specified litre-based volume units for the current tenant.
     *
     * @param units litre-based volume unit names to enable
     */
    void enableUnitVolumeLitre(List<String> units) {
        enableUnitVolumeLitre(units as String[])
    }

    /**
     * Enables the specified litre-based volume units for the current tenant.
     *
     * @param units litre-based volume unit names to enable
     */
    void enableUnitVolumeLitre(String... units) {
        tenantPropertyService.setString('UNIT_LITRE', units.join(','))
    }

    /**
     * Returns the tenant-configured time units.
     *
     * @return enabled time unit names, or an empty list if none are configured
     */
    List<String> listUnitTime() {
        String units = tenantPropertyService.getString('UNIT_TIME')
        if (units) {
            return units.split(',') as List<String>
        } else {
            return []
        }
    }

    /**
     * Enables the specified time units for the current tenant.
     *
     * @param units time units to enable
     */
    void enableUnitTime(QuantityUnit... units) {
        enableUnitTime(units as String[])
    }

    /**
     * Enables the specified time units for the current tenant.
     *
     * @param units time unit names to enable
     */
    void enableUnitTime(List<String> units) {
        enableUnitTime(units as String[])
    }

    /**
     * Enables the specified time units for the current tenant.
     *
     * @param units time unit names to enable
     */
    void enableUnitTime(String... units) {
        tenantPropertyService.setString('UNIT_TIME', units.join(','))
    }

    /**
     * Returns the tenant-configured power units.
     *
     * @return enabled power unit names, or an empty list if none are configured
     */
    List<String> listUnitPower() {
        String units = tenantPropertyService.getString('UNIT_POWER')
        if (units) {
            return units.split(',') as List<String>
        } else {
            return []
        }
    }

    /**
     * Enables the specified power units for the current tenant.
     *
     * @param units power units to enable
     */
    void enableUnitPower(QuantityUnit... units) {
        enableUnitPower(units as String[])
    }

    /**
     * Enables the specified power units for the current tenant.
     *
     * @param units power unit names to enable
     */
    void enableUnitPower(List<String> units) {
        enableUnitPower(units as String[])
    }

    /**
     * Enables the specified power units for the current tenant.
     *
     * @param units power unit names to enable
     */
    void enableUnitPower(String... units) {
        tenantPropertyService.setString('UNIT_POWER', units.join(','))
    }

    /**
     * Returns the tenant-configured energy units.
     *
     * @return enabled energy unit names, or an empty list if none are configured
     */
    List<String> listUnitEnergy() {
        String units = tenantPropertyService.getString('UNIT_ENERGY')
        if (units) {
            return units.split(',') as List<String>
        } else {
            return []
        }
    }

    /**
     * Enables the specified energy units for the current tenant.
     *
     * @param units energy units to enable
     */
    void enableUnitEnergy(QuantityUnit... units) {
        enableUnitEnergy(units as String[])
    }

    /**
     * Enables the specified energy units for the current tenant.
     *
     * @param units energy unit names to enable
     */
    void enableUnitEnergy(List<String> units) {
        enableUnitEnergy(units as String[])
    }

    /**
     * Enables the specified energy units for the current tenant.
     *
     * @param units energy unit names to enable
     */
    void enableUnitEnergy(String... units) {
        tenantPropertyService.setString('UNIT_ENERGY', units.join(','))
    }

}
