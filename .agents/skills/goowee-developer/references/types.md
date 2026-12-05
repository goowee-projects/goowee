# Money and Quantity

Use the Goowee value types when a value needs to keep its unit or currency together with its number. This lets forms and typed-value serialization retain that context instead of treating the value as an unlabelled number.

## Choose the type

| Type | Use it for | Examples |
| --- | --- | --- |
| `Money` | An amount of money in a currency | Price, salary, account balance |
| `Quantity` | A measured amount or count with a unit | Distance in kilometres, mass in kilograms, stock in pieces |

Use `BigDecimal` or another numeric type only when the number has no currency or measurement unit. Import the Goowee types from `goowee.types` and units from `goowee.types.QuantityUnit`.

## Declare and construct values

Declare the property with the value type. For GORM persistence, include the property name in the domain class's `static embedded` list, as the existing domain classes do. This shows only the relevant part of a domain class; follow the [domain classes reference](domain-classes.md) for the complete class structure:

```groovy
import goowee.types.Money
import goowee.types.Quantity
import goowee.types.QuantityUnit

class TProduct {

    Money price
    Quantity stock

    static embedded = ['price', 'stock']
}
```

Construct values with an explicit unit or currency when the business meaning requires one. Prefer the `BigDecimal` constructor with a decimal string for exact decimal input; the `Number` overload converts through `double`.

```groovy
Money price = new Money(new BigDecimal('12.50'), 'EUR')
Quantity weight = new Quantity(new BigDecimal('2.5'), QuantityUnit.KG)
```

The constructors default `Money` to `EUR` and `Quantity` to `QuantityUnit.PCS`. Set these explicitly when a different currency or unit is required. The amount fields have a GORM scale constraint of six decimal places, and the currency field is limited to three characters. Use a three-letter ISO 4217 code for currency. The type does not perform currency exchange.

## Arithmetic and conversions

`Money` addition and subtraction between two `Money` values require the same currency; mismatched currencies throw `ElementsException`. Multiplication or division by a number preserves the currency. The implementation also accepts a numeric addend or subtrahend, but prefer `Money` operands for monetary totals so same-currency compatibility is checked. Multiplying `Money` by `Quantity` returns `Money` and multiplies only the numeric amounts; it does not interpret or convert the quantity's unit.

`Quantity` addition and subtraction convert the right-hand value to the left-hand value's unit, so the result uses the left-hand unit. Current `Quantity.convert()` support covers mass, length, area, and cubic-volume units. It does not currently implement conversions for time, litre-volume, power, energy, or dimensionless/count units. `Quantity` multiplied or divided by a number keeps its unit; quantity-by-quantity multiplication is not implemented. Do not assume units can be converted just because both values are `Quantity` instances: choose compatible units and check the supported conversion before using quantity arithmetic.

For example, converting and adding lengths within the supported dimension works as follows:

```groovy
Quantity total = new Quantity(new BigDecimal('1'), QuantityUnit.M)
    .plus(new Quantity(new BigDecimal('50'), QuantityUnit.CM))
// total is 1.5 M
```

## Forms and display

Use the corresponding `MoneyField` or `QuantityField` for these properties in a form. The form does not infer a control from the domain property type: `form.validate = TDomainClass` supplies constraints, while each `addField` call specifies its control class. `MoneyField` defaults to EUR and two decimal places. `QuantityField` defaults to two decimal places and has no selectable units until `availableUnits` is supplied; configure `defaultUnit` as needed. When a value is assigned, each control updates its displayed currency or unit from that value. See the [controls reference](controls.md#quantityfield) for control properties and examples.

The framework registers `Money` and `Quantity` as typed values during application startup. Application code does not need to register them again.
