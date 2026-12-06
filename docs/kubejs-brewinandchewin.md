# KubeJS: Brewin' and Chewin' recipes

roll_mod registers KubeJS recipe schemas for every Brewin' and Chewin' recipe type
(`roll_mod_server` module, `compat/kubejs/BnCKubeJSPlugin`, loaded through `kubejs.plugins.txt` only when KubeJS is present).
Scripts use `event.recipes.brewinandchewin.<type>()` instead of `event.custom({...})`.
The plugin serialises with B&C's own codecs, so the recipe is the one B&C would read from a datapack.
B&C's built-in recipes can also be filtered, replaced and removed (`event.replaceInput`, and so on).

Optional keys are written only when a script sets them. Otherwise B&C's defaults apply.
`unit` defaults to the loader's unit, which is millibuckets on NeoForge.

Recipes are built like Modern Industrialization's KubeJS recipes. The constructor takes the process
parameters, then inputs and outputs are chained with `itemIn`, `fluidIn`, `itemOut` and `fluidOut`.
A call that breaks a rule (a 5th item, a second output) throws in the script and drops that recipe.
A recipe left without what B&C needs (no `itemIn`, no output) is reported in the KubeJS log
against its script line and skipped. The server keeps loading.

## Value forms

| Kind | Accepted |
|---|---|
| Items in | the usual KubeJS ingredient forms: `'id'`, `'#tag'`, `'2x id'` |
| Items out | `'id'`, `'2x id'`, `Item.of('id', 2)` |
| Fluid in | `'#c:water'` or `'minecraft:water'` (1000 mB), `'500x #c:milk'`, `Fluid.of('id', 250)`, or `(fluidOrTag, amount)` |
| Fluid out | `Fluid.of('id', 250)`, or `(fluid, amount)` |

## `brewinandchewin:fermenting` (keg)

```js
keg.fermenting()                              // B&C's defaults: temperature 3, 9600 ticks
keg.fermenting(temperature, fermentingTime)   // time in ticks, or a duration such as '4m'
```

- `.itemIn(ingredient)`: 1–4 item inputs in total. The keg has no stack sizes, so `'2x id'` takes two slots.
- `.fluidIn(...)`: the base fluid, at most one. Optional.
- `.itemOut(stack)` or `.fluidOut(fluid)`: exactly one result.
- `.temperature(n)`, `.fermentingTime(t)`: the same as the constructor arguments.
- `.experience(x)`: B&C's default is 0.
- `.category('drinks' | 'meals' | 'misc')`: the recipe-book tab. B&C's default is drinks.
- `.unit('millibuckets' | 'liters' | 'droplets')`: the unit the amounts are written in.

```js
ServerEvents.recipes(event => {
  const keg = event.recipes.brewinandchewin
  keg.fermenting()
    .itemIn('2x minecraft:wheat').itemIn('minecraft:wheat_seeds')
    .fluidIn('#c:water')
    .fluidOut(Fluid.of('brewinandchewin:beer', 1000))
    .experience(1).id('kubejs:fermenting/beer')
  keg.fermenting(4, '2m')
    .itemIn('minecraft:wheat')
    .fluidIn(Fluid.of('minecraft:milk', 250))
    .itemOut('2x minecraft:cookie')
    .category('meals')
})
```

## `brewinandchewin:keg_pouring`

```js
keg.keg_pouring()
  .fluidIn(Fluid.of('brewinandchewin:beer', 250))   // or .fluidIn('brewinandchewin:beer', 250)
  .itemIn('minecraft:glass_bottle')                 // the container
  .itemOut('brewinandchewin:beer')
```

Leave out `itemIn` only when the output item has a crafting remainder; otherwise B&C rejects the recipe.
The other methods are `.strict(bool)`, `.canFill(bool)` and `.unit(...)`.

## `brewinandchewin:create_potion_pouring`

```js
keg.create_potion_pouring(fluidAmount).itemIn(container).itemOut(output)
```

The potion fluid comes from the container, so there is no `fluidIn`.
The other methods are `.canFill(bool)` and `.unit(...)`.
B&C registers this type's serializer only when Create is installed. Without Create, KubeJS reports
"Serializer ... is not found".
