"""Welcome: Read this first. The finished example for all other chapters."""
from frame import *

QUESTS = [
    quest('welcome_hello', 'Hello There', [
        'This book takes you through **Aetherworks** one step at a time, from your first ore to a machine that never runs dry. Follow the lines from left to right, and take the diamond shapes beside them if you like.',
        'Most quests notice by themselves when you are done, and they never take your things. A few only have a tick box, like this one. Click the box, then the reward.',
    ], [check('I am ready')],
        rewards=[xp(5)], big=True, icon='machine_frame', subtitle='How this book works'),

    quest('welcome_guide', 'The Other Book', [
        'You got an **Aether Guide** when you first joined this world. Hold it and right-click to read. This quest book tells you what to do next, and the guide has the pictures, numbers and building plans.',
        'Lost it? Put a book and a copper ingot together on a crafting grid to make a new one.',
    ], [item('aether_guide')],
        after=['welcome_hello'], rewards=[gift('minecraft:bread', 4)]),

    quest('welcome_settings', 'Make It Yours', [
        'Is the game too easy or too hard? Open the Mods list, choose Aetherworks and press Config. The presets **Relaxed**, **Challenging** and **Hardcore** change many settings at once, and Challenging is the normal game.',
        'World settings belong to one world, and most of them work at once. Shared settings change ores and vanilla recipes, so they need a restart, and new ores only appear in new land.',
    ], [check('Good to know')],
        after=['welcome_guide'], rewards=[xp(5)], side=True, icon='minecraft:comparator'),

    quest('welcome_recipes', 'Looking Things Up', [
        'This book names the things that you need, but it does not show every recipe. The mod **JEI** does. With it installed, you can also look up what each machine makes and what each ritual needs.',
        'You can play without JEI too. The Aether Guide shows the most important recipes.',
    ], [check('Good to know')],
        after=['welcome_guide'], rewards=[xp(5)], side=True, icon='minecraft:crafting_table'),
]
