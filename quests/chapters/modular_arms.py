"""Modular Arms: Build your own tools from parts."""
from frame import *

QUESTS = [
    quest('ma_manual', 'The Manual', [
        '**Modular Arms** lets you build tools and weapons from parts, and you choose what each part is made of. Craft the **Weaponsmith\'s Manual** from a book and a flint.',
        'It lists every material with its strengths, and every upgrade that you can add. Scroll or use the arrows to turn the pages.',
    ], [item('modulararms:manual')],
        after=['welcome_hello'], rewards=[gift('minecraft:stick', 8)]),

    quest('ma_patterns', 'Patterns', [
        'Two planks and two sticks make four **Blank Patterns**. Put one of them together with a crafting table to make a **Stencil Table**.',
        'In the Stencil Table, put in a blank pattern, pick a part with the buttons and take the carved pattern. Did you carve the wrong one? You can carve it again into any other part.',
    ], [item('modulararms:blank_pattern'), item('modulararms:stencil_table')],
        after=['ma_manual'], rewards=[gift('minecraft:oak_planks', 8)]),

    quest('ma_stations', 'Two More Tables', [
        'A crafting table and a flint make a **Part Builder**. Put in a pattern and a material, and take the finished part. The pattern is kept, so you can use it as often as you like.',
        'A crafting table and an iron ingot make a **Tool Station**. It puts your parts together, and later it repairs and improves your tools.',
    ], [item('modulararms:part_builder'), item('modulararms:tool_station')],
        after=['ma_patterns'], rewards=[gift('minecraft:flint', 4)]),

    quest('ma_pickaxe', 'A Pickaxe of Your Own', [
        'Carve patterns for a **Pickaxe Head**, a **Binding** and a **Tool Rod**, make the parts and put all three in the Tool Station. The head takes 3 material and the others 1 each, and a flint head with wooden parts will do at first. If the Smeltery module is installed, iron, copper and gold parts must be cast there.',
        'Your pickaxe never breaks for good. When it is worn out, put it in the Tool Station with the material of its head.',
    ], [item('modulararms:pickaxe')],
        after=['ma_stations'], rewards=[gift('minecraft:torch', 16)]),

    quest('ma_weapon', 'Something Sharp', [
        'Build any one of the four weapons. The **Dagger** is the simplest, with only a Sword Blade and a Tool Rod. It strikes very quickly, but not hard.',
        'The **Broadsword** needs a Wide Guard as well, and the **Rapier** a Crossguard. The **Battleaxe** is made of an Axe Head, a Binding and a Tool Rod, and hits hard but slowly.',
    ], [either(item('modulararms:broadsword'), item('modulararms:rapier'), item('modulararms:dagger'), item('modulararms:battleaxe'))],
        after=['ma_stations'], rewards=[gift('minecraft:cooked_beef', 4)], side=True),

    quest('ma_modifiers', 'Make It Better', [
        'Put your pickaxe in the Tool Station together with redstone. Every 10 redstone give one level of **Haste**, so it mines faster, and you can add them bit by bit.',
        'A new tool has 3 slots for such modifiers, and each kind uses only one slot, whatever its level. Your tool gains experience as you use it, and each level up to 10 adds a slot. Tick the box when you have added your first modifier.',
    ], [check('I have added a modifier')],
        after=['ma_pickaxe'], rewards=[gift('minecraft:redstone', 5)]),
]
