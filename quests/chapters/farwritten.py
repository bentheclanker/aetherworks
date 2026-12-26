"""Farwritten: Write your own worlds."""
from frame import *

QUESTS = [
    quest('fw_ink', 'Ink and Paper', [
        'With **Farwritten** you write a book, and the world that it describes becomes real. Such a world is called an age, and every page stands for one thing in it.',
        'Start with a **Bottle of Ink**, made from a glass bottle and an ink sac, or two pieces of coal. Then turn 4 paper into 4 **Blank Pages**. The Scribe\'s Companion explains everything in detail, and a book and a feather make a new one.',
    ], [item('farwritten:ink_bottle'), item('farwritten:blank_page')],
        after=['welcome_hello'], rewards=[gift('minecraft:paper', 4)]),

    quest('fw_page', 'Your First Page', [
        'Craft a blank page, your ink and something that shows the subject. Dirt gives a page for **Hills**, wheat seeds give **Plains** and a clay ball gives **Seas**. Drawing a page only takes a little of the ink.',
        'Not every page can be drawn, so look for others in the chests of dungeons, mineshafts and temples. A villager at a writing desk becomes a **Scrivener**, who sells pages.',
    ], [adv('farwritten:page')],
        after=['fw_ink'], rewards=[gift('minecraft:feather', 2)]),

    quest('fw_desk', 'The Writing Desk', [
        'Craft a **Writing Desk** and a **Folio**. Right-click the folio with your pages to put them in, then lay it on the desk. The desk copies pages and binds books.',
        'You only need to find each page once. The folio always keeps one page of each kind, and the desk writes the others from paper and ink.',
    ], [item('farwritten:writing_desk'), item('farwritten:folio')],
        after=['fw_page'], rewards=[gift('minecraft:leather'), gift('minecraft:string')]),

    quest('fw_waybook', 'The Way Home First', [
        'A book that leads to an age only takes you there, not back. So prepare your return before you leave. Craft a **Blank Waybook** from a book, an ender pearl, lapis lazuli and ink.',
        'Stand at a safe spot at home and use it. It becomes a **Waybook** that leads back to exactly this place, from any world.',
    ], [adv('farwritten:waybook')],
        after=['fw_desk'], rewards=[xp(20)]),

    quest('fw_worldbook', 'Bind a World', [
        'Choose pages at the desk, give the book a title and bind it for 1 leather, 1 string, and some paper and ink. One page is enough, for example Hills, and whatever you leave out is up to chance.',
        'Order matters: write a colour or a size before the thing that it describes, so Red and then Sky. Pages that contradict each other make the age unstable. The desk warns you before you bind.',
    ], [adv('farwritten:worldbook')],
        after=['fw_waybook'], rewards=[gift('minecraft:torch', 16)]),

    quest('fw_age', 'Page One', [
        'Pack food, tools and above all your **Waybook**. Then use the worldbook and click its picture. The age is made the first time, so this can take a moment, and the book falls to the ground where you stood.',
        'To go home, use the waybook in the same way. It stays behind in the age, so make another one for the next trip.',
    ], [adv('farwritten:age')],
        after=['fw_worldbook'], rewards=[xp(40)], big=True),

    quest('fw_rift', 'There and Back Again', [
        'Have you lost your waybook in an age? Every age has a **Homeward Rift** in a ring of standing stones. Look for it between 300 and 800 blocks from the middle of the age, which is at x 0 and z 0.',
        'Step in, and you are back at your bed or respawn point. Go home through a rift once to finish this quest.',
    ], [adv('farwritten:rift')],
        after=['fw_age'], rewards=[xp(20)], side=True),

    quest('fw_anchor', 'Hold Still', [
        'Greedy pages such as Rich Ores, and careless writing, make an age unstable. Then hazards such as lightning, meteors or decay may strike near you, unless they are switched off in the settings.',
        'An **Anchor Stone** keeps them out for 24 blocks in every direction, so build your base around it. Make it from a block of amethyst, copper, obsidian and **Stabilising Salt**. Used on decay, the salt turns it back into dirt.',
    ], [item('farwritten:anchor_stone')],
        after=['fw_age'], rewards=[gift('minecraft:amethyst_shard', 2)], side=True),

    quest('fw_frame', 'A Door That Stays Open', [
        'A crystal frame turns a book into a door that works both ways. Make **Portal Crystals** from amethyst, an ender pearl and quartz from the Nether, and craft them into **Crystal Frames**. Build a closed ring 3 wide and 4 high, corners too, with exactly one **Book Holder** in it.',
        'Carry 10 more portal crystals, because the frame on the other side is built from them. Then put a worldbook in the holder, or a waybook to join two places in the same world.',
    ], [adv('farwritten:frame')],
        after=['fw_age'], rewards=[xp(40)]),

    quest('fw_loader', 'Awake All Night', [
        'Without anybody in it, an age sleeps, and nothing grows or works there. Use a **Frame Loader** on an open frame to keep both ends of it running. It takes portal crystals, eyes of ender, blaze rods and a lodestone.',
        'Pipes and hoppers can work through the frame too, so a machine in one world can feed another. Connect them to the blocks of the frame, not to the opening.',
    ], [adv('farwritten:loader')],
        after=['fw_frame'], rewards=[xp(20)], side=True),
]
