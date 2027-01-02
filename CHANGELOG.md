# What's New in Counselor

## Unreleased

- Transfer Troops (424) now lists only your nation's local commanders and the garrison. Review flags saved transfers to another nation as errors.

### Dragon claims

- In Dance of Dragons games, a new dragon rider claimed with a horn is announced to every nation as a rumor. Ordinary travel and hatching do not announce a claim.

## 01-JAN-2027 - v2.1.965

### Named Dragonbinder horns

- At the end of movement, a carried named horn automatically drives away its matching dragon if the rider belongs to another nation, including an ally. No order is required and the bearer keeps the horn. Explicitly sounding the horn still works and consumes it as before.

### Experimental 3D map

- Explore your turn in an optional 3D map with terrain, settlements, forces, landmarks and visible map markers. Select **3D view (experimental)** in Map Settings; the familiar 2D view remains available.
- Map selections, order targets, routes, ranges and city-development overlays work with Counselor's existing tools. The interface follows your light or dark theme while the landscape stays in daylight.
- Windows and Apple Silicon installer packages include the 3D engine. No separate browser, Python installation or runtime download is needed. Mac player testing is still pending.

### Characters and turn review

- Choose **My dragons** in the Characters list to see the dragons ridden by characters from your nations.
- Character results list carried magic items below skills and powers, including in the detached window.
- Review now groups competing recruitment orders with optional equipment shortages under one checkbox. Individual order limits and required materials stay visible.
- Sailing checks no longer flag an unrelated Muster order when your fleet needs no cargo space or the port belongs to another nation.
- Fleets stop when they reach land unless a continuous river lets them sail through. Route planning now checks that rivers connect across hex borders and charges the actual cost of reaching shore.
- The threat map now shows where a fleet can sail next turn after stopping on an ordinary shore.

### Map interaction

- Dropping a results or orders file onto the 3D map opens the turn through the same flow as the 2D map.
- 3D map clicks update matching location cells, Hex Info and map tools through the same selection event as 2D, without changing the selected character.
- Switching data tabs or clicking an already-selected row restores that row's hex without reloading unsaved orders. Clearing the selection clears the tag and location highlights in both views.
- The 3D selected hex has a stronger outline at every zoom level. Map routes stay behind the Selected Hex panel.
- Submit status changes retain the loaded upload icon while changing its color.
- Selecting a character returns keyboard focus to the order list after table selection finishes, so typing an order's first letter works again.

### Map Area

- The map now measures range from where a character leaves a group or takes command of troops. It still accounts for any movement they make afterward.

### Clearer magic item discoveries

- When a character investigates a landmark, newly processed nation results group the magic item locations they discover under one heading naming the character and landmark. The locations stay together, without blank lines between them.

### Website (clashlegends.com)

- My Games and manual uploads now identify orders files for a different player, game or turn. Use Counselor to load a teammate's orders.
- Eliminated nations leave the active roster after the next sync; completed turns remain in game history.

## 30-DEC-2026 - v2.1.964

### Easier order entry

- New city sales default to the maximum quantity; national sales default to 100%. Entered amounts are preserved.
- Assassinate is hidden below the game's minimum natural rogue skill. All still shows it, and saved orders remain editable.
- Map Area uses the planned location when movement resolves first, including known leader movement. Other coordinate orders keep their usual starting point.
- Recruitment defaults to the existing Rusted/None equipment options. Saved equipment choices are preserved.
- In results with updated dragon orders, Dragonfire Ultimatum requires an enemy city. Fly on Dragonback appears when a living dragon follows the character. Select All to see it anyway.

### Pact of Ice and Fire

- The character who invokes the Pact and the commander who receives the troops now both see how many troops arrived.

## 28-DEC-2026 - v2.1.963

### Dance of Dragons

- In eligible two-player games, the first time one or both players miss the deadline, the game gets one extra day. After that, the usual missing-order rules apply.
- The **Game** tab shows whether the extension was used as of the latest results.

### Website (clashlegends.com)

- Check **My Games** for the live deadline and remaining protection. For another day, both players can vote to pause. Accelerated games can run as soon as both orders arrive unless the server confirms a voted pause first.

### Retire Troops

- **Review** now estimates how many troops could drown if you retire too many transport ships, even on land. It shows how many ships you can safely retire or, for mixed ship types, how much carrying capacity to keep.
- Turn results now explain why troops drowned and how many were lost. Commanders receive a single disbandment notice.

## 26-DEC-2026 - v2.1.962

### Hide Other Character

- You can now select known neutral and enemy characters in the same hex from the **Hide Other Character** target list, even in older results.
- Neutral and enemy characters resist. Take their highest skill including bonuses, divide by four and round down. Subtract that amount from your Diplomat skill. Success is capped at **60%**. Both characters hear about the attempt, even if it fails.
- Hiding your own, friendly or allied characters works as before. Hidden characters can still act, but orders targeting them fail for the rest of the turn.

## 26-DEC-2026 - v2.1.961

### Drawing a wild dragon to its horn

- A wild dragon can now fly to the bearer of its named horn in one legal move. The bearer must be free, have Valyrian blood and have no dragon of their own. Keep both hexes clear of armies.
- When the dragon arrives, sound the horn next turn with **order 195** to try to bond. If you still have the chance and let it pass, the dragon will leave if it can, and there's a **5% chance** you'll lose the horn.
- Horn descriptions and turn reports explain how to attract a dragon, when troops kept it away and what happened if you missed your chance.

### Defending against dragonfire

- At turn end, opposing ridden dragons in the same hex offset each other's strength. An equally strong defense can stop the attack entirely. Wild dragons strike independently.
- Your commander's skill reduces the strength left after interception. Fortifications in your own or an allied city then absorb **20% of the remaining damage per level**. A level 3 fortification absorbs 60%.
- Reports now explain what protected your troops. Cities report losses among their defenders and can tell you when they resisted a Dragonfire Ultimatum.

### Scorpions and sieges

- Bring Trebuchets for a siege. Scorpions now deal twice their platoon's attack to walls instead of a fixed amount. They no longer grant the fixed siege engine bonuses to Siege and Ultimatum.
- Scorpions still split their volley evenly among enemy dragons in battle. A 100-point volley against two dragons assigns 50 points to each. Battle reports now show how many dragons were hit or slain and whether the walls held.
- BattleSim uses the siege values in the results file you open. Older results keep their original values.
- The Troops tab's Siege filter and the Armies tab's siege count now include troops whose wall damage depends on their attack. Each unit counts once.

## 25-DEC-2026 - v2.1.960

- On turn 0, Finances, Nations and Review now account for selected startup packages. Changing a package updates the forecast and order prices. Finances lists grants, loan payments and the upkeep of new troops separately.
- Review can flag a cash shortage before the first turn. The estimate leaves out random rewards and any packages the game may choose for unspent points.

## 25-DEC-2026 - v2.1.959

- Financial Review now uses the same thousands separators in the installers and portable editions for all five languages. The gold amounts are unchanged.

## 25-DEC-2026 - v2.1.958

### Check your treasury before submitting orders

- Review shows how much gold you need from sales to avoid bankruptcy and how much you need to keep your planned tax rate. It also estimates what your sales could earn if demand holds. An automatic tax increase can lower city loyalty.
- In games with startup packages, these warnings start after turn 0.

### Emergency aid and inherited assets

- In all games, eligible nations facing bankruptcy during turns 1–3 can receive up to 15,000 gold once. The emergency tax target is 90% for Recruits and Veterans and 99% for Seasoned players. Captains and Colonels receive no aid.
- When you inherit assets, you receive a financial summary and an upfront payment covering two turns of any added net upkeep. Inherited cities with low loyalty can receive a boost if no enemy army is present.
- The Alchemist can no longer steal during game setup or a turn 0 rerun. Theft remains possible from turn 1 onward.

### Map exports

- Exported map legends grow to fit every terrain, symbol and nation entry. Columns account for translated label widths, and small A1 symbols keep enough space for readable labels.

## 24-DEC-2026 - v2.1.957

### Anel Um-inspired maps

- Fixed a map crash when more than eight nations have armies in one hex. Seven markers and a +N badge represent crowded hexes; hovering lists every known army alongside any city-development details. Applies to all tilesets.
- Added optional A1 map artwork inspired by Anel Um. Select A1 in the map tiles setting for flat terrain, drawn roads and waterways, bridges and crossings, and coast-colored landing markers.
- A1 draws settlement sizes and hidden variants, fortification levels and fortified ruins, cyan capital rings, H/P dock and port labels, black coordinates on white backing, and nation-colored circles for armies and triangles for navies. Grouped nation markers use a triangle when a navy is present. Existing army grouping and map tools remain in use; other tilesets retain their current artwork.

### Finances and order costs

- The forecast now accounts for more army upkeep discounts, including Naval Stores for ships anchored at your own docks or ports. Order fees reflect the skill required by the order and your nation's powers.
- Recruitment estimates include troop discounts and charge for a new army only once per commander. Editing or reloading orders keeps the cost on the first recruitment.
- Improved estimates for bridges, docks, city upgrades and money transfers. Fortify City now shows the reduced cost when forced labour applies.
- Reloading orders refreshes the gold total even when it drops to zero. When you load orders manually, Counselor reports incomplete recruitment orders and continues loading the remaining orders.

### Website (clashlegends.com)

- A holiday illustration welcomes each player once, through January 3. Click, tap or press Enter to continue.

## 22-DEC-2026 - v2.1.955

### Clearer order review

- Recruitment review counts planned Conjure Mounts spells before recruitment in the same city. It shares the supply across orders and warns only about uncovered mount demand, assuming the spells succeed.
- Move & Join review explains NPC, hiding and diplomacy conflicts. Army-command reminders are informational, and earlier planned changes are taken into account. Unresolved targets and unknown diplomatic relations do not produce speculative warnings.

### Map ranges

- Range contours show 8, 12, 16, 20 and 24 at their six corner hexes, with matching colors and readable labels across map styles and zoom levels.

### Website (clashlegends.com)

- Request each game's results once per calendar day. Confirmations show when you can request that game again and explain that different games may arrive about 15 minutes apart.

## 15-DEC-2026 - v2.1.954

### Simpler, safer Windows setup

- Windows setup opens with Install / Update and finishes with one Finish click. Customize remains available for changing the folder; updates reuse the existing installation folder. Removed the brief preparation window before setup.
- Updates preserve properties.config and player-created files, including upgrades from older installers and changes of installation folder. Failed upgrades recover those files; uninstalling the new version leaves player files intact.

### Skills, powers and learning tips

- Characters have a Skills & Powers tab explaining reported skills, Challenge, item contributions and conditional powers. Unmodified skills start collapsed; modified skills show their sources. Expand/collapse choices are remembered while switching characters. Incomplete foreign reports are identified without inventing missing bonuses.
- Did you know? adds seven topics covering Skills & Powers, PDF appearance, correction notices, Chronicles, automatic game starts, deadline extensions and team surrender, with new Reports and Website categories in all five languages.

## 08-DEC-2026 - v2.1.952

### Clearer turn reports and corrections

- Corrected results can include a GM notice explaining what changed. It is highlighted in the results email and included in the EGF, PDF and HTM reports. Counselor shows a notification with selectable, copyable details, also available in your nation's Results panel.
- Newly generated HTM reports use a dark theme with clearer headings and tables. Click a section heading to collapse or expand its contents. Styling, controls and character portraits are embedded; only the map remains separate. Printing uses a light background and includes collapsed sections.
- PDF reports support an optional dark background. Standard white reports remain the default.

### Troop catalogue fixes

- Corrected confusing duplicate Reaver and Bloodrider entries in affected scenarios' newly generated results. The GoT power that grants Reavers now uses the current troop type. The Dothraki Horn now uses the current Bloodrider troop type.
- Clarified names for distinct troop types. Five War of Dwarves and Orcs types now appear as Yeoman Bowmen, Shock Cavalry, Mercenaries, Light Infantry and Forest Rangers; Longbowmen remains a separate type.

### Counselor fixes

- Fixed a crash opening Did you know? or What's New in installed Counselor. Loading hints also work with the bundled runtime.
- Missing results files produce one concise warning without duplicate error logs or a stack trace. Failed attempts to open corrupt compressed files now release the file handle.

### Website (clashlegends.com)

- Choose light or dark PDF reports in My Configuration. The preference applies to newly generated PDFs and is separate from whether PDFs are attached to email.
- Eligible new games start automatically once nation slots are filled and teams and signups pass validation. Games requiring GM setup remain manual; queued rosters are protected from changes through old signup forms.
- Former players can open finished games' Chronicles even when scoring records are absent. A clearer message explains when final processing and upload are still pending.

## 03-DEC-2026 - v2.1.951

- Did you know? introduces 20 practical topics through passive loading hints and a modeless browser in Help. Browse explanations, follow available links to tools, or hide individual tips from loading; preferences are remembered.
- Help also provides an offline What's New view and retains About/update access. The loading-hint preference is available in both the browser and Settings.

## 02-DEC-2026 - v2.1.950

### Plan city growth and map distances

- City development highlights growth opportunities with one contour: white up to Metropolis, green up to Burgh, and optional amber up to Town. It uses visible cities and known powers, includes empty-land planning and an explicit SNA preview, and explains ownership and blockers on hover. The map dropdown includes Town-only growth and remembers that choice; nation planning selectors appear only when useful.
- The map's radial Range command draws colored hex-edge contours at 8, 12, 16, 20 and 24 hexes instead of numbered markers. Contrasting outlines stay readable across map styles and night mode.

### Coordinate orders with less noise

- At turn 0 in custom-package games, the Nations tab shows allies' loaded package orders and their parameters, using the same read-only order view as allied characters.
- Review hides optional recruitment weapon/armour shortages by default. Enable them with a checkbox that remembers your preference; required recruitment-material warnings remain visible, and the summary counts hidden findings.
- City threat tooltips identify unnamed armies in your selected language and show each army's known hex, including in older turn files.

### Fixes

- The Windows system theme uses non-native tab drawing to avoid a native-theme crash. Tabs may look slightly different; other themes keep their existing tab style.
- Order dropdowns skip selection when there are no candidates.

### Website (clashlegends.com)

- Request your team's surrender from My Games when every active teammate agrees. Each player has one vote. Current-turn orders still run before elimination; in a two-team game, the opponent wins. All active players are notified when the surrender is recorded.

## 30-NOV-2026 - v2.1.949

- Nation messages are separated into **Results** and **News and Rumours**. New turn reports keep your nation's orders and their effects together in execution order within Results; public announcements appear separately. Older reports remain readable, and empty message bullets are hidden.
- The Baratheon startup package honours the commander's chosen name and gender. If a requested name is unavailable, the report identifies the replacement name.
- Turn reports avoid duplicate disbandment notices that incorrectly call a commander's army a garrison. Naming a character no longer reports a skill adjustment when blank or zero skills stay unchanged.

## 30-NOV-2026 - v2.1.948

- Fixed an error opening winter turn results when a city in the report has an unknown owner.

## 30-NOV-2026 - v2.1.947

### Dragon encounter protection

- Scorpions, First Age Dragons, and LoM Dragons are immune to damage from end-of-turn dragon encounters. In mixed armies, their share of damage is discarded rather than transferred to other troops. Encounter reports identify protected troops on both sides. Normal battles and wild-dragon movement rampages are unchanged.
- Troop descriptions show the percentage of dragon encounter damage avoided.

## 29-NOV-2026 - v2.1.946

### Thematic startup choices

- Added nation-specific startup choices across the current GoT, Greek Battles, WDO and First Age templates; Dance of Dragons keeps its symmetric setup.
- The Nations order list shows eligible packages; the Actions catalogue remains complete.
- New training, siege, evacuation, settlement, ruler-visit and economic powers use the same calculations in turn processing and relevant forecasts.
- Existing package order is preserved; new packages execute afterward using the current cities and characters.
- Package help explains each new choice's benefit, point cost, required inputs and limits.

### Startup package corrections

- Martell's desert army-defense and city-attack bonuses now apply in the shared combat calculations.
- Automatic startup package allocation selects suitable targets for reinforcements, settlements, roads and bridges; packages without legal targets are skipped.
- Starting-metropolis fortification upgrades now work, while retaining the maximum fortification level.
- Corrected the 125K bank-loan name and the reinforcement description to match its configured troop count and 20-turn duration.

### Client fixes

- Fixed a casualty-simulator crash when older results omit troop values for Wasteland terrain.
- Opening Counselor without a game no longer overwrites the saved split-pane position.

### Website (clashlegends.com)

- The website announcement summarizes the new startup choices and where they apply; game-setting descriptions use player-facing language.

## 20-NOV-2026 - v2.1.945

### Clear rules settings

- Game settings distinguish **Standard Rules** from **New Trial Rules**, without duplicate inherited labels. Trial games retain the standard recruitment and movement calculations.

## 20-NOV-2026 - v2.1.944

### Keep planning without interruptions

- City-growth warnings now stay in Review instead of asking for confirmation while you enter orders. Invalid troop quantities stay highlighted in their cell so you can correct them or press Escape.
- Routine messages no longer interrupt with a dialog. Click the status bar to revisit operation details, download progress and recovery actions after notifications disappear.
- Settings, search, token setup and BattleSim analysis tools stay modeless. Settings cancellation preserves unrelated changes; resets and diagnostic-file replacement use explicit actions in the operation details.
- BattleSim supports inline variant names, direct replacement of pinned comparisons and a persistent warning when unidentified troops make a forecast a lower bound.

### More accurate upkeep forecasts

- Financial forecasts apply free troop upkeep to the cheapest eligible troops across the nation first, matching the updated turn calculation. For nations with only the fast-troop allowance, the forecast is the same whether eligible troops march together or in separate armies.

### Website (clashlegends.com)

- New game requests offer Standard rules or New Trial Rules, which adds the current trial features to the template's rules. Changing the game type keeps your rules choice.

## 20-NOV-2026 - v2.1.943

### Plan naval movement

- The new army movement editor is now the default, with destination entry, readable directions, cost and allowance feedback. Set `ArmyMovementEditor=classic` in your local `properties.config` to use the old editor.
- Navies can enter and anchor on land through a Landing side; movement ends there unless an existing navigable route allows continuation, with normal terrain costs and departure rules unchanged.
- MovSim, both movement editors, automatic routes and range forecasts follow the same Landing rules; saved directions remain intact when movement stops early.

### Check sailing capacity before submitting

- Actions Review now flags insufficient transport capacity, using troop weights and available same-nation garrison ships.
- Straightforward earlier recruitment and troop transfers are included, including splitting land troops into a new commander's army. A supported plan that leaves enough capacity produces no capacity finding.
- Competing recruitment, shared garrison ships and complex troop changes are marked for checking rather than presented as a guaranteed forecast. Review never blocks saving or submitting orders.

## 19-NOV-2026 - Game templates and report updates

### Refreshed maps for new games

- **Updated GoT templates** now cover Dance of Dragons (897), Aegon (853), GoT08 teams (888), GoT13 Gun Boat (880), FFA (854), Battle Royal (877), GoT12 teams (901), and GoT20 two-team (799), Iron Price (890) and four-team (817) games.
- **Geography has been reconciled:** revised terrain and coastlines, connected rivers and streams, corrected roads, and bridges or fords that match their water crossings. Cities affected by the revised landforms have been repositioned with their dependent setup, and the Red Keep has been added where appropriate. Scenario cities, teams and intentional map-compression differences remain distinct.
- **Landing marks are now added to maps and allow navies to enter the hex.**
- These are templates for **new games**; existing campaigns keep their maps. The legacy GoT12 New Rules template remains available until the next rules-standardization phase.

### Five game-setting standars applied to all templates

- when in a team game, an eliminated nation's assets pass to its team.
- limits city-size upgrades near other large cities, with the existing capital, Night's Watch and Greyjoy exceptions.
- the information network broadcasts major events such as deaths, city captures and large battles; it is suppressed for Death Match and hidden-player games.
- enables a random early finish near the game's turn limit, with the chance increasing each turn.
- either forbids city ownership transfers  or permits transfers only for cities up to size 3- town, subject to the usual requirements.
- These keys describe **settings**, not five rules enabled in every game. These are not the new rules. Their allocation depends on the template and requested game type; this map update does not make the planned rules standardization live.

### Website and final reports

- **Chronicle Stats** now includes order outcomes, living character roles, held magic items and startup-package selections alongside the victory-point, city, troop, fleet and treasury histories. Explore available history with filters and download chart images or data.
- **Newly generated results spreadsheets** distinguish automatic order rejection from success, count only recorded item possession, preserve decimal values and add definitions, filters and frozen headers. The released results exporter adds nation/team army-food sheets; files generated with this version count each army's carried food once. Existing spreadsheets are unchanged.
- **Final-game email update:** a prominent Chronicle link, recorded winner/team and eliminated player nations appear earlier in the released email layout.
- **Results & Stats** in My Games and **View final game report** in Counselor take you to the finished game's Chronicle; older reports keep their available views.

### Released game fixes

- **Movement combat:** completed land and naval arrivals can trigger the movement-combat round that was previously missed.
- **Siege Engines:** selects the siege troop from the nation's roster, including Dance of Dragons Trebuchets.
- **Detached NPCs:** avoids a crash when a detached character has companion-related guard abilities.
- **Ultimatum reports:** clearly explain when a nation's population is immune to surrender by Ultimatum.

## 17-NOV-2026 - v2.1.942

### Army and fleet routes

- While entering army or fleet directions, press **Backspace** or click **⌫** beside **Erase** to remove the last step without retyping the whole route.
- Choose a destination with the map button beside the destination coordinates to fill in the lowest-cost route up to 24 movement points. Routing uses the current troops, food and movement settings; the normal per-turn allowance remains visible. Review or edit the directions before saving the order.
- SAIL requires ships in the actual army. An empty or zero-quantity ship roster no longer substitutes hypothetical ships; use All to simulate sailing instead.
- Reopening an evasive army movement now preserves its mode and movement costs instead of resetting it to Normal.

### Movement editor preview

- An optional editor adds destination entry, readable directions, cost and allowance feedback, troop assumptions, and icon buttons for removing the last step or clearing the route.
- To try it, set `ArmyMovementEditor=preview` in your local `properties.config` and restart Counselor. Classic remains the default during feedback; use `ArmyMovementEditor=classic` to return to it.

## 11-NOV-2026 - v2.1.941

### Final game reports

- Open **View final game report** from the Victory Dashboard to explore Chronicle statistics in your browser. Sign in on the website; reports become available after the game ends.

### Website (clashlegends.com)

- **Results & Stats** in My Games opens the Chronicle directly on its charts, with standings retained for older reports.
- Chronicle graphs are visible together by default. Explore victory points, score composition, cities, land forces, fleets and treasury, with downloadable data and chart images.

## 01-NOV-2026 - v2.1.940

### Support

- Prepare a ZIP of today's logs and the previous two days from About, then open an email draft to the GM. Attach the ZIP manually; credentials are redacted from exported copies.

### Map tools

- Close the radial menu after selecting a map tool so it no longer covers MarchSim's first step and movement cost. World Builder menus stay open as before.

### Loading orders

- Load order files from a folder oldest first by file modification time, so newer copies take precedence when a player has multiple files.

### Website (clashlegends.com)

- The homepage no longer loads an unused script.

## 28-OCT-2026 - v2.1.939

### Browser upload recovery

- When website browser verification blocks an order upload, show the saved file and offer to open My Games or the orders folder.
- Explain the separate recovery options for orders submitted on behalf of another player and stand-by orders.
- Read clear website messages during uploads, token retrieval and order-status checks instead of raw HTML pages.

## 28-OCT-2026 - v2.1.938

### Website login recovery

- Website verification and error pages can no longer replace your saved website login during token retrieval or order-status checks.
- Clear corrupted website login text on startup while keeping your token; a successful website response restores the login.

## 17-OCT-2026 - v2.1.937

### Clearer magic-item descriptions

- Magic-item descriptions now show numeric power values, including activation percentages, without unresolved placeholders or duplicate chance text.
- Select and copy descriptions from both the Magic Items tab and a character's magic-item panel.
- Hide redundant "None" entries within dormant powers; show "None" once when the item explicitly has no powers or other secondary description.
- Indent dormant powers beneath their heading, with activation chances and other modifiers one level deeper.

### Navigation

- The Actions tab now uses a reference-book icon to identify the catalog of available commands.

## 16-OCT-2026 - v2.1.936

### Review recruitment before sending orders

- Review now checks recruitment requests against each city's current capacity and stores, including competing commanders, troop multipliers and recruitment-related nation powers.
- Separate warnings cover materials needed to raise troops, weapons and armour, and food explicitly requested for armies. Muster's automatic food allowance produces no provisioning warnings; food findings belong to a commander who actually requested food.
- Valid blank quantities mean maximum recruitment and blank food means none. Review shows concrete problems only, without generic requests to recheck orders or explanations presented as findings.
- Gold warnings compare troop purchases with the current treasury. Action/new-army fees, other orders, movement, production and success rolls are not simulated.
- Select a Review row to read its full explanation below the list. Enter or double-click goes to its actor; the Slot column identifies the order.

## 16-OCT-2026 - v2.1.935

### A compact battle workspace

- The roster now separates army names, layer marks, and soldier/ship counts. Use Columns for morale, land/naval strength, compact rows, and reset; column widths and density are remembered locally.
- Unknown size bands and quantities remain visible. Nation grouping, hostility details, and selection follow the army when its nation changes.
- Platoon actions now sit above their table. Ctrl+Enter runs, Ctrl+Shift+D clones a variant, Ctrl+Shift+P pins, and Ctrl+Shift+B compares; these shortcuts leave active text/cell editors and child dialogs alone.
- Ground scrolls on short screens to keep army selection visible, including 1920x1080 at high display scaling.
- Fixed a crash when closing BattleSim after opening Diplomacy.

### Compare named battle variants

- Rename and clone a variant from Analysis. Run it, then pin the completed result; compare up to six pinned runs from the same variant family, including changed inputs, separate soldier/ship totals, layer outcomes, and full reports.
- Pins are session snapshots: later edits do not change them. They survive closing individual variants and are cleared when the last related battle closes. Saved battle files keep their existing format.
- Fixed Run staying disabled when a battle initially opened ready to fight.

### Battle readiness at a glance

- Sea, land, and city icons beside Run show initial army eligibility. Separate badges flag unknown morale, empty or unidentified troops, and assumed diplomacy.
- Click an icon for details or to reach the relevant army editor. The readiness control stays available when Run is blocked; a ready battle can still contain assumptions.

### BattleSim controls organized by task

- Army actions now sit above the roster. Analysis, save/share, and help commands have their own menus; Diplomacy, Fill defaults, Run, and Results stay visible.
- The battlefield map button now says Change. Press F10 to open the analysis menu from the keyboard.
- Pending army, city, and troop edits are applied before commands. Invalid numbers stay visible for correction, and continuous table editing keeps its next cell open.

### Pick where your battle happens

- **Choose a battlefield hex from the map** using the map button in BattleSim's Ground panel. Keep the force you assembled and bring in the destination's city, terrain, and visible armies.
- **Compare different destinations:** choosing another hex replaces its imported defenders while retaining your staged forces and their edits. Terrain and city values remain editable.
- Saved battles retain the chosen battlefield. New saves use BattleSim format 2; older saves with a battlefield coordinate still open. For older files without one, paste their armies into a battle opened from the map.
- Fixed army paste and saved-battle loading incorrectly reporting a missing nation when the turn file indexes nations by names or other keys.

### Check for updates when you want

- **Check for updates from About**, without restarting Counselor just to discover a new version. Download it through the same update flow used at startup.
- Portable JAR and Mac updates still apply on the next launch: checking from About turns two restarts into one. Windows installer and Windows portable users follow the download or installer flow.
- Repeated update clicks now share one download instead of starting competing copies.

## 11-OCT-2026 - v2.1.934

### See who can reach your cities, and how soon

*A new Threat column on the Cities tab, and a matching map layer under Map overlay style.*

- **Every city of yours now says how many turns away the nearest hostile force is.** Red means it can be standing on you next turn, amber the turn after. Sort the column and your front line comes to the top.
- **The tooltip names them** - which army, whose, and how soon.
- **Armies you have not scouted are counted too, at their worst.** You cannot see what is in them, so the Counselor assumes the fastest troops that nation could field and says which it assumed. It also assumes they are fed and not moving evasively, and that they will force-march, because all of those make them faster and the point of the column is not to be pleasantly surprised.
- **The map layer outlines the ground a hostile force reaches next turn**, so you can see where a border is thin before you commit an army somewhere else. The two-turn answer stays in the Cities column, where it is attached to a city you can do something about - as a map band it covered a third of the world and told you nothing.
- **No mark is not a promise.** An army you have never seen is not in your turn file at all, so the Counselor marks danger it can prove and stays quiet otherwise - the same way the city growth cap works.
- **The second turn is a ceiling for an army on foot, and a real answer for a fleet.** Leftover movement does not carry over between turns, so a land force shown as two turns away might take longer. A fleet is worked out properly: it can land this turn and march inland the next, which is what an invasion looks like.
- **Nobody is assumed to be creeping.** An army that moved evasively last turn is counted at full speed, because all it has to do is order a normal move next turn.
- **Your teammates are not threats.** In a locked-team game the alliance is read from the team itself, so a teammate camped next to your city no longer lights up red.

### Army movement ranges no longer cross the ocean

- **Click an enemy army in the Armies tab and the shaded range is now shaped like the terrain.** For an army you have not scouted it used to be a perfect circle that ignored water, rivers and mountains and reached about three times too far, because an army with no visible troops was being costed as if every hex were flat and free.
- **An army carrying ships shows where it could sail as well as where it could march.**
- **A fleet sitting in port now shades the sea lanes it can actually use**, instead of a circle over land and water alike. A fleet with no navigable water next to it shades nothing, which is the honest answer.
- **The Cities tab sort order and column widths reset once** on this upgrade, because the new Threat column changes the table. Set them again and they stick.

### Review your whole turn before you send it

*A new Review button, next to Save orders.*

- **One list of everything worth a second look**, instead of five warnings that each appeared once, somewhere else, and were gone. Open action slots, cities that cannot grow, meet-ups that will miss, and two of you walking into the same empty hex.
- **It names every actor you left unplanned, not just one of them.** The old message was overwritten each time it found another, so with five characters half-planned you heard about one.
- **New: it spots most rendezvous that will not happen.** Order a character to move somewhere and join one of your leaders there, and if that leader is going to end the turn somewhere else, the review says so. The move still happens; the joining does not, and until now the only way to find out was the turn result. Of every order in the game, this is the one most often thrown out before it is even attempted.
- **Actors you have not got to yet are hidden by default.** Early in a turn that is almost everyone, and those rows buried the ones worth reading. One tick box brings them back, and the Counselor remembers how you left it.
- **Double click any line to jump straight to it**, the same way quick search does.
- **Nothing here blocks or changes anything.** It is a second pair of eyes, not a gate: you can send a turn with every line still on the list.

### Scout and recon markers sit on the right hex

- **A character under orders to blockade is no longer drawn one hex away.** Setting a blockade points a character in a direction but does not move them, and the map was reading that direction as a march. Any scout, recon or map area order from a blockading character - or from one moving a city - was marked on the hex next door.
- **A character travelling with a leader but marching off on their own** is now marked where they are actually going, not where the group is going. And one who is simply riding along with no orders of their own is marked at the group destination instead of where the group started.

### The map now looks where you are looking

- **On opening a turn, the map centres on the list you are actually on.** It used to centre on your capital whatever tab you landed on, so if you reopened on Characters your first character was often off screen entirely.
- **That also made order ranges look broken.** Plan a move and the range outline was drawn correctly - around a hex you could not see. It was there all along.

### Your window remembers every desk you work at

*The Counselor now keeps a separate window size and position for each of your screen setups.*

- **Dock, undock, plug in a projector - every arrangement gets its own memory.** The last three are kept. Set the Counselor up the way you like it at the desk and the way you like it on the laptop, and each comes back the way you left it.
- **Stretch it across two monitors and it stays stretched.** A window that is already sitting comfortably where you put it is never moved or resized.
- **A window saved on a screen you no longer have comes back on one you do**, centred and whole, instead of opening past the edge where you cannot reach it.
- **Too big for the screen in front of you? It is fitted to that screen** - shrunk to fit, pulled back inside the edges, and never shrunk so far that you cannot grab the title bar.
- **It all happens on its own.** Nothing to set up, nothing to switch on.

## 09-OCT-2026 - v2.1.933

### Your magic items finally tell you what they do

*The Magic Items tab on a character used to be a bare list of names.*

- **Every item now carries its history and its powers**, on the character tab as well as the nation-wide one, read from the same place so the two can never drift apart.
- **A power states its rule, not just its name.** "Immovable" only means something if you already know what it means; it now reads "Cannot be moved: dropped on the ground if its bearer moves away." Those explanations have been in the game data for years and nothing had ever shown them to you.
- **Powers inside powers are listed too**, indented under the one that holds them - so when an item works only half the time, you can see that before you plan a turn around it.

### The Cities tab tells you which cities cannot grow

*Only in games where city size is capped by how close the next big city is.*

- **The Size column turns amber on a city that cannot be upgraded**, and the tooltip names the city standing in the way and the hex it sits on - the same two facts the Judge gives you in the turn result, except now you get them before you spend the order.
- **The city detail pane says the same thing in words**, under the size line.
- **A new filter, "Growth capped"**, lists every one of your cities in that state at once.
- **And it asks before you spend the order.** Save Improve City Size on a city that is currently capped and the Counselor says which city is in the way and asks whether to save it anyway. It asks rather than refuses, because the answer can change during the turn: take the blocking city, raze it, or let its loyalty drop a size, and the upgrade goes through. The gamble stays yours.
- **The Size column now sorts by size** instead of alphabetically.
- **Only your own cities are judged**, and only where the rule is actually switched on. A capital is exempt, as is the Night's Watch on the Wall.
- **No mark is not a promise.** A big city hidden from you does not appear in your turn file, so the Judge can still refuse an upgrade the Counselor had no way to see coming. A mark is reliable; the absence of one is a best guess.

### A failed save no longer strands an hour of orders

- **If saving your orders fails, you are offered another folder** instead of being left with the orders only in memory and no way to redirect them. This came from a real afternoon lost: the orders folder was on a cloud drive, the mount dropped for a minute, and there was no way out but to close the window.
- **It works for any cause** - a disconnected drive, a read-only folder, a locked file, a full disk.
- **The log no longer claims to have saved a file it did not write**, and submitting now correctly reports a missing file rather than trying to attach one.

### Magic item names sort where you expect

- **No item name starts with "The" any more**, so you no longer have to look in two places in a drop-down. The Iron Throne is now Iron Throne, The Painted Table is Painted Table, and so on. The two items called The Lens are now Celebrimbor's Lens and Celebrimbor Lens, next to the rest of his work.
- These names arrive with your turn file, so they change from your next turn onward. Older turn files keep the old names.

## 29-SEP-2026 - v2.1.932

### Your orders no longer vanish into a blank target

*The commonest wasted turn in the game, and it was silent.*

- **An order with an empty target is now refused before it is saved.** If the picker had nothing to choose from - a curse aimed at an enemy character on a hex where every character present is friendly, for instance - the order was accepted, sent, and thrown out by the Judge. All you got back was "Wrong parameters." and a lost action.
- **You are told at once, and told what is missing**, while you can still do something about it.
- **Repeat no longer hangs when it hits one.** Using Repeat on an order the client had to refuse could lock the window up.

### The map draws scouting the way YOU want it

*A new button on the map toolbar, beside the scouts toggle. Your choice is remembered.*

- **Moving outlines** - the crawling dashes, as they are today.
- **Still outlines** - the same picture, standing perfectly still.
- **Classic circles** - the dashed circle the map marked scout targets with for years, back exactly as it was.
- **And what the drawings mean:** long dashes are your own scout and recon orders, short ticks are an ally's, and the shaded hexes are ground that two orders both cover, which is effort you could be spending elsewhere.

### The Battle Simulator says what happens to the city

*Send four armies at one city and you had to read four army icons to work out whether the walls fell.*

- **The city now reports for itself**, under its own layer: the defence you had to beat, how much of it your siege engines knocked off first, the attack each of your armies brought, and what the walls gave back to each of them.
- **It names who ends up holding the city** - the army and its nation - so you can see in advance which of several attackers walks away with it.
- **Every outcome says where the city lands**, including razed, repelled, and the walls falling with nobody left to hold them.

### Fixes

- **The old Battle Simulator opens on Charge again.** An army loaded from your turn came in on whatever tactic it carried, which is Standard until you order one - and Standard has no casualty order, so the platoon column on the right was blank with nothing to explain it. Every army now opens on Charge, as it always used to, and the Tactic box is right there to change it.
- **"Copy to spreadsheet" is now "Export via copy"**, with a tooltip of its own, so it is no longer mistaken for Copy army.
- **Paste army now says when there is nothing to paste** instead of doing nothing at all.

---

## 28-SEP-2026 - v2.1.931

*A same-day fix release for yesterday's 2.930. If you installed 2.930, please take this one - two of the things it fixes are in the feature we wrote to you about.*

### Fixes

- **"What do I need?" crashed whenever it found an answer.** The Battle Simulator's new backwards search threw an error the moment it worked, so it only appeared to run when it failed to find anything. Fixed.
- **The result screen cut the last army in half.** With four or more armies, the casualties table and the city table both sliced their bottom row. They now size themselves to what is in them, whatever your font or display scaling.
- **Clone army could crash the old Battle Simulator.** Creating a new blank army and then cloning it threw an error. Fixed.
- **The portraits download now shows how far along it is.** The progress note said "Downloading file..." from start to finish and never showed a percentage.
- **Fill defaults no longer interrupts you every time.** It explains what unidentified troops are worth once per window, then gets out of the way - the status line and the jump to the army still say it on every press.

---

## 27-SEP-2026 - v2.1.930

### Ask the Battle Simulator what you NEED, not just what happens

*Open a battle, select a platoon, and press **What do I need?**. The simulator runs itself backwards.*

- **"1,850 Heavy Infantry takes the city. 1,800 does not."** Pick the platoon you would reinforce, say whether you want to take the city or hold the field, and it finds the smallest number that gets you there.
- **It tells you when numbers are not the answer.** Against an enemy with better troops, piling on men makes the battle longer rather than winnable, and the simulator says so plainly instead of reporting a defeat. That is the moment to look at training, weapons, tactics or who is commanding, and now you are told to.
- **Open as a battle** turns the answer into a real simulation you can inspect, rather than a number you have to trust.

### A tactics grid, because you cannot know what he will choose

*Your enemy picks his tactic fresh every turn, so nobody can predict it. **Tactics grid** answers the useful question instead: which of yours holds up worst.*

- **Every tactic against every tactic, over the whole battle** - sea, land and the assault on the walls. Both halves of a tactic count: the strength it gives you, and the order your platoons take casualties in.
- **Two recommendations, and they are different questions.** *Safe* is the tactic whose worst case is best, whatever he does. *Sharp* is for when his own plan ties his hands.
- **It can pin him down.** If his siege engines have to survive to reach your walls, most of his tactics simply lose them on the way - so he cannot really choose those, and the grid greys them out and names what beats the ones he has left.

### Fill in what you do not know about the enemy

- **One button fills every blank on every enemy army** from averages taken out of your own turn results: morale, commander skill, and army size worked out from the size band you were told.
- **It never touches your armies or anything you typed**, and pressing it twice does nothing the second time.
- **Then it jumps to the army that needs you most** - the biggest one whose troops nobody has identified - and says so, because that is the one figure the Counselor cannot work out for you.

### Save a battle, send it to an ally, paste an army into it

- **Save and Open.** Keep a battle, or send it to an ally so he can press Run himself and see your assumptions rather than your conclusions.
- **Copy result** puts the whole outcome on the clipboard as plain text, ready to paste into an email.
- **Copy army and Paste army** move one army between battles, between turns, between games, and between two players' Counselors.
- **Clone window** forks a battle so you can change one thing and compare side by side. Every window is stamped with the time it was opened, so four of them are still easy to tell apart.

### On the game server

- **Drowning is no longer a dice roll.** When a fleet loses its last ship within reach of shore, how many of its troops drown is now set by the fleet commander's skill: 25% with no commander at all, 18% at skill 50, down to 11% at skill 100 or better. The range is exactly what the dice could already produce - what changed is that it is now earned rather than rolled, and the simulator can tell you the number in advance. **This is already live on the server.**

### Smaller things

- **Copy in the Battle Simulator matches the old spreadsheet layout again**, column for column, so sheets built against it keep working. The Land and Navy strength columns are now the right way round - they had been swapped for years.
- The Learn City action's help now describes what you actually get, on success and on failure.

---

## 26-SEP-2026 - v2.1.929

### The Battle Simulator now fights the whole battle

*The hex menu now offers **BattleSim (Old)** and **BattleSim (New)**. Both are live so you can open the same hex in each and compare; the old one is unchanged. The suffixes go away, and the old one with them, once the new simulator has a release behind it.*

- **A battle on one hex can be three fights, and the simulator used to run one of them.** It resolved the land battle and stopped. If a fleet met a fleet, or an army stormed a city, none of that appeared in the result, so the numbers you were shown described part of a battle and did not say which part.
- **It now runs all three, in the order the turn runs them**: the sea battle first, then the landing and the land battle, then the assault on the city. A fleet that loses its ships at sea puts fewer troops ashore. An army mauled ashore storms the walls with what is left. Each stage starts where the last one finished, and the result shows that carry-over so you can follow it down the page.
- **One table per stage.** The sea table counts ships, the land and city tables count troops, and each one begins with what actually entered that stage. Before, everything was one table and a fleet of 40 ships carrying 900 infantry would have been shown as a force of 940 in a battle where only 40 of them could be hit.
- **The verdict says what became of your fleet and of the city**, not just who is left holding the field. Those can disagree and both be true: an attacker can lose every ship and still take the hex, or be thrown back off the walls and still be standing on the ground outside them.

### Simulate battles you are not in

- **In a locked alliance or team game you can now open the simulator on any hex where two nations are about to fight**, not only hexes where you have an army. The simulator works out who is hostile to whom from the team flags, exactly as the turn does.
- This was the single biggest reason **Run simulation** used to sit disabled on a hex where a battle was obviously coming.
- **In a free-for-all game it is different, and there is a reason.** Your turn results carry a foreign nation's diplomacy only when it points at *you*, so a fight between two other nations genuinely cannot be read from your file. The simulator will not guess: it marks the pair as assumed neutral and leaves Run disabled rather than invent a war. **Declare the relationship yourself in the Diplomacy panel and it runs.** A battle you are in is never affected, because your own diplomacy is complete.

### Set the diplomacy yourself

- **The simulator now has a Diplomacy panel**: the full grid of who is hostile to whom, read from your turn results and **editable**. Change a relationship and every number on the screen moves with it, so you can ask "what if they declare on me" without waiting to find out.
- It is where you fix a battle the simulator will not start. In a free-for-all, or any pair your results cannot show, one declaration here turns Run on.
- The panel stays open while you work, so you can change a relationship, run, and change it again without closing anything. It also reads properly on the dark theme, which it did not at first.

### It tells you what it cannot know, and how to fix it

- **The armies blocking the run are marked in the roster**, so you can see at a glance which one is the problem instead of hunting for it.
- **An enemy you have not scouted arrives with no troops and no morale**, because that is all your turn report knows about it. The simulator says so plainly and lets you type in what you think is there. Its answer is only as good as what you tell it, and now it is honest about which numbers came from you.
- **Where a rule is genuinely a roll of the dice, you are told the range** rather than shown one draw dressed up as a forecast. If a fleet loses its last ship within reach of shore, the troops it was carrying drown at around 18 percent, and the turn itself still varies. Expect the survivors to move a little either way.
- **Change the Terrain and the city's defences move too.** They used to ignore it, so a nation whose walls are stronger in the mountains kept its flat-ground defence no matter what you chose. Every other number on the screen had changed.

### Reading the result

- The window now fits a 1366x768 laptop screen without hiding its own buttons, the results page scrolls at a sensible speed with the mouse wheel, and the numbers are right-aligned so you can compare columns down a row.
- Armies are grouped under their nation in the roster, and each one carries three small marks, one per stage, showing where it fights and where it does not.
- Morale you type is kept when you press Run again, and half-finished edits in a number box are no longer thrown away when you click somewhere else.

### Elsewhere

- **The resource-path toggle on the results window shows its own tooltip** instead of the one belonging to the button next to it.

## 18-SEP-2026 - v2.1.928

### The battle simulator no longer edits your real armies

- **Experimenting in the battle simulator used to change the army you were experimenting with.** Open it on a hex, swap a platoon's troop type to see how the fight would go, and the army in your Armies tab, on the map and in your order lists quietly changed to match. It stayed changed for the rest of the session.
- **Fixed: the simulator now works on its own private copy.** Change quantities, training, weapons, armour or troop types as much as you like. Nothing you do in there touches the armies in your turn.
- **Your real armies in the game were never affected.** The orders file Counselor uploads carries your commands, not your army composition, so nothing wrong was ever sent to the server. The damage was to what Counselor showed you afterwards - which still mattered, because you might have planned a turn against numbers the simulator had changed behind you.
- If you ever avoided the simulator because it seemed to mess things up: it did, and it does not any more.

## 12-SEP-2026 - v2.1.927

### See where your scouts are actually looking - and where they overlap

- **Scout Area, Recon Area and Map Area now draw the ground they will really uncover**: the target hex and the six around it. The map used to mark a scout with a circle that had nothing to do with the area the order covers - for Map Area it was drawn at the target but sized like the diplomat's reach, which is eight hexes wide rather than one.
- **Ground that two scouts both cover is shaded.** If you queue two scouts close together, the hexes they share light up, so you can see at a glance that you are paying twice for the same look. Move the targets **three hexes apart** and the shading disappears completely - that is the point at which two scouts stop treading on each other.
- Shading is a warning, never a block. Doubling up on one area is sometimes exactly right - each order rolls separately for spotting armies - so Counselor shows you the cost and leaves the decision to you.
- **Click any hex and the information panel tells you which scouts cover it**, by name. Useful after the fact: picking a target on the map saves the order and moves you straight to the next one, so this is how you check what you just did.
- Your own scouts and your allies' are told apart by the pattern of the outline - long dashes are yours, short ticks are an ally's. Allied scouts only appear once you have loaded team orders, and they are worth watching: uncovering the map is shared with your allies, so their scouts count against yours.
- The outlines are magenta and they crawl, so they cannot be confused with rivers, roads or the lines showing where your characters and armies are marching.
- **The scouts button on the toolbar works properly now.** It used to take its on/off state from the fog-of-war button, so it ignored whatever you had chosen last time.

### When you and an ally are both walking into the same empty hex

- If you and another player are each sending a character to the **same empty hex**, the map now says so: a marker slides along the end of each of your movement paths, both pointing at the hex you are converging on. It is the "we each sent someone to found a camp there" mistake, which costs two actions to do one thing.
- Click the hex and the information panel names both characters and their nations, so you can see who else is going there after the animation has scrolled out of sight.
- Only for an **empty** hex. If there is a city, a character or an army waiting there, both of you going is usually the whole point, so nothing is flagged.
- Only across **different players**. Two of your own characters, or two nations you play yourself, are your own plan and you can already see both sets of orders.
- As with the scout rings, it is a warning and never a block. Converging on purpose is a perfectly good plan.
- The markers are the same magenta as the scout borders, so magenta always means the same thing: Counselor thinks you may be paying twice for one result. Your own and your allies' actual orders stay blue and cyan.

### Website (clashlegends.com)

- **"Any Nation" is a real draw again.** Asking for ANY nation had quietly become a fixed allocation - the same sign-ups produced the same board every time the page was opened. It is a genuine random draw once more, redrawn each time you look. Games where nobody picks a nation are the ones this fixes most, since every seat in them is an ANY seat. You still will not be handed a nation you have just played.

## 09-SEP-2026 - v2.1.926

### Muster Armies was charging for troops it never raised

- **Muster Armies could take the full price in mounts and leather from a city and then raise a handful of troops.** One report had three cities each pay for 400 or 500 rangers and receive **eight**.
- The cause: the order worked out what each city could raise from **that city's** stores, then quietly re-checked the number against the stores of the city **your commander was standing in**, and cut the count without cutting the bill. When your capital was briefly short of mounts, every city in the muster was cut to whatever the capital had left.
- Fixed. Each city is now measured, capped and charged against its **own** stores throughout, and the bill always matches the troops that actually arrive.
- The player who reported it has had the missing troops added to the cities in question.

### Muster now charges what it always should have

Three costs came out of the same fix, so you may see a muster cost more than it used to:

- **Iron, bronze, steel and food are now deducted** when you muster a troop that needs them - scorpions, warships and the First Age types. The order was already refusing to raise more than your stores allowed, but it never took the payment.
- In **New rules** games, troop types that use several recruiting slots each now **consume the slots they should**. Muster was charging a fraction of them, leaving the pool open for a second recruit the same turn.
- **Wood** is measured against the city doing the recruiting, like everything else.
- If your nation has a power that lets a city recruit cavalry without spending mounts or leather - the capital, or a city in the desert - **that power now works during a muster**, in the city it applies to. It never used to.

### Battle Simulator no longer disappears on you

- Opening the Battle Simulator and changing the **nation**, **tactic** or **filter** before picking an army crashed the tab. Pick the army first or afterwards, either way it holds up now.

## 01-SEP-2026 - v2.1.925

### Attack Enemy is back in the Commands list

- **Attack Enemy stopped being offered** to a commander standing on an enemy army, garrison or navy. It has been missing since 2.924, and ticking **All** was the only way to reach it.
- The new "there has to be something here to attack" check was reading the *other* nation's diplomacy - which your Counselor is never sent - so it decided every enemy was a neutral. It now reads **your own** diplomacy, the same view the Diplomacy tab shows you.
- If you lost an attack this week because the order would not appear, this is why. Sorry about that.

## 30-AUG-2026 - v2.1.924

### The Greek world is hand-painted now

- Every one of the **91 characters** in the Greek scenario has a **new hand-painted portrait**, in a warm fresco style. Leonidas, Xerxes, Pyrrhus, Orpheus, the muses - all of them, replacing the flat two-tone faces.
- Characters **without** a portrait of their own are painted too: the eight class-and-gender defaults for Greek games now match the same style, so nobody is left as a silhouette in a room full of paintings.
- Get them by refreshing your portraits pack. It downloads separately from the Counselor.

### Knowing the rules before you spend the action

- In games that limit which cities can change hands, **Transfer Ownership of City now tells you the size limit up front**, in the order help. Before, you found out from the turn results after the action was already spent.

### Website (clashlegends.com)

- **Choose how fast your game runs** when you request one. **Run at deadline** is the classic behaviour; **Accelerated** runs the turn the moment the last player submits, so nobody waits on an empty clock. A second accelerated option runs early **but keeps the original schedule**, so the next deadline does not creep forward.

## 29-AUG-2026 - v2.1.923

### Domination scoring now shows up where it belongs

- Some **team** games are won on **city domination points** instead of victory points. The Counselor now recognises those games: the **domination chart** is available, and the **Victory Dashboard** ranks you on the same measure the Judge actually uses to pick the winner.
- Until now only Battle Royale games got this, so a team game scored on domination quietly showed you the wrong number.

### Website (clashlegends.com)

- **Every game type is now explained on the page.** The New Games list ends with a short definition of each one, and the same explanation follows the type box when you request a game, updating as you change your pick. "Gun Boat" and "Battle Royale" are no longer names you have to already know.
- **Hidden Team is now its own type**, instead of sharing the Gun Boat entry. Gun Boat is a Death Match with hidden identities; Hidden Team is Locked Teams with hidden identities.
- **Fixed sides is now part of Locked Teams** - it was never a different kind of game, just a different way of picking your nation. Games like War of Dwarves and Orcs work exactly as before.
- **Requesting a game got clearer**: name your own game, sort the base-game list by any column, pick Landmarks and New or Classic rules, and a player count the scenario actually supports. Email updates on your requests are now on by default.

## 27-AUG-2026 - v2.1.922

### Characters without a portrait now look like your house

- Until now every character without a portrait of their own was drawn from a small set of flat blue silhouettes, identical in every game.
- They are now **hand-drawn portraits**, one per class and gender, and each is **painted in your nation's colour** - a Lannister commander and a Stark commander no longer look the same. The cloak and background take the house colour while faces, armour and weapons stay as drawn.
- Each portrait is also **framed in your nation's border colour**, the same colour your cities carry on the map, so allies and rivals read at a glance.
- Characters with a portrait of their own are completely unaffected.

### No two of them look alike

- Two characters of the same class, gender and nation used to be drawn **pixel-identical**, so a court of ten looked like one person repeated ten times.
- Each character now gets its own **framing** - mirrored or not, and closer or wider - fixed for that character, so it never changes from turn to turn.

### An anonymous figure for those you cannot identify

- A character whose class you cannot see - an **enemy scouted at a distance**, or one who has **died** - used to fall back to a hooded figure with a dagger, which quietly suggested a class you had no way of knowing.
- Those now show a **deliberately anonymous hooded figure** instead. It still carries the nation's colour and frame, so you know whose it is, without being told anything you should not know.

## 25-AUG-2026 - v2.1.921

### Default portraits now match the world you are playing in

- Last release gave every character without a portrait a **default drawn for their class and gender**. Those defaults were the same everywhere, so a Greek strategos and a Westerosi knight were drawn identically.
- Now each scenario can carry **its own set of default art**. **Greek** scenarios get a Spartan crimson set and **Fire & Dragons** gets a Targaryen black set, both new this release. **Game of Thrones** scenarios are wired up too and keep the standard art for the moment, with their own set to follow.
- Nothing changes for a character who already has a portrait, and if your portraits pack is not up to date you simply keep seeing the standard defaults until it is.

### Fog of war is easy to see again on the flat map

- The new **flat** tileset borrowed its fog-of-war tile from another set, and the pale grey it used sat too close to the terrain colours, so the edge between explored and unexplored ground was hard to pick out.
- Fog now has its **own dark tile** on the flat set, so unexplored hexes read clearly at any zoom.

### The portraits pack is less than half the size

- The portrait artwork was stored far heavier than it needed to be. It has all been re-encoded, so the **portraits download drops from 10.2 MB to 6.8 MB** even with 24 new images added, and the artwork looks the same.
- Your **turn PDF gets smaller too** - the biggest ones were running close to the size limit some mail providers enforce, and they now land well under it.

## 25-AUG-2026 - v2.1.920

### Landmarks on the map are drawn properly now

- The ten landmark icons - **cave, henge, igloo, lake, standing stones, ruins, temple, tower, weirwood** and the unknown-site marker - were flat black-and-white line drawings that got lost against the terrain. They are all redrawn **in colour**, same size, same places.

## 24-AUG-2026 - v2.1.919

### Characters finally look like what they are

- Until now, every character without a portrait of their own was drawn as the **same hooded rogue** - your commanders, your emissaries, your wizards, all of them. That image was only ever a placeholder, sitting there since 2017.
- Now a character without a portrait gets a **default drawn for their class and their gender**: a helmed warrior for commanders, a hooded figure with a staff for wizards, a hooded figure with a dagger for agents, a scribe with quill and book for emissaries.
- If a character has several skills, the portrait follows their **strongest natural skill**, so a commander who dabbles in magic still looks like a commander.
- Characters with their own portrait are unaffected, and the artwork arrives with your portraits pack - Counselor picks it up automatically if you have **Auto-download portrait updates** ticked, or offers it once next time you start.

### A new, cleaner map style

- **Settings > Map > tileset** has a new option: **flat**. Terrain is drawn in flat colour with no texture, using the same palette as the **Chronicle** replay map on the website, so the two now read alike.
- Easier on the eye at low zoom, and it makes armies, cities and order markers stand out more than the textured sets do. The other four tilesets are unchanged - switch back any time from the same dropdown.

## 23-AUG-2026 - v2.1.918

### Dialogs can no longer hide behind a floating window

- With **Hex View** open, pressing submit could show the confirmation dialog **behind** it. The dialog blocked every click, but you could not reach it, and you could not close the Hex View either because the dialog had priority. The only way out was to kill Counselor. Reported from game 892.
- The same trap applied to every other window you can float: **detached data tabs**, the **portrait popup**, and the **order help** and **order picker** popups. Any of them could swallow a dialog the same way.
- All of them now sit above the main window without sitting above dialogs, so a dialog always comes to the front where you can answer it. Detaching, re-docking and re-opening behave exactly as before.

### Windows come back on screen after you undock a laptop

- Drag **Hex View** or a detached **Results** popup onto a second monitor, close Counselor so the position is remembered, then undock. On the next launch the remembered position named a screen that no longer existed, so the window opened somewhere you could not see or drag it, while still taking focus.
- Counselor now checks the remembered spot is actually on a screen you have, and falls back to opening over the main window when it is not.

## 16-AUG-2026 - v2.1.917

### See how far an order reaches, right on the map

- Many orders can only target a hex **within a certain distance** - move a character, map an area, pick up an item. Until now the only way to know what was in reach was to open the drop-down and read the list.
- Now the map **draws a thick border around every hex the order can reach**, the moment you pick that order. Movement orders show a wide ring, short-ranged ones a tight one, and the border follows the edge of the map where the range runs off it.
- **Choose your own colour** in **Settings > Map > Hex Range Color**. It defaults to white, and whatever you choose is outlined in the opposite shade so it stays readable over dark sea as well as pale desert. It stays the same thickness however far you zoom in or out.
- The border shows how far the order **reaches**. A hex inside it can still be refused for other reasons - dry land for a ship, a city where the order needs one - exactly as the drop-down already refuses it.

### Changing an order no longer leaves the old order's number behind

- If you picked an order, saved it, then changed that slot to a **different** order, the previous order's value could be carried into the new order's box - a movement's hex **0512** turning up as a recruit **quantity**, a **gold** amount, or a **512%** figure. Counselor now only carries a value across when the new order genuinely expects the same kind of thing, so a hex target still survives when you swap one hex order for another.

### Startup packages you cannot buy are no longer offered

- On turn 0, the package list included packages restricted to another scenario or another nation, which the Judge would then refuse. The list now offers only what your nation can actually take. Ticking **ALL** still shows everything, and anything already saved in a slot stays listed.

### Smaller things

- On orders with many parameters, the **ALL** checkbox and the order buttons no longer get pushed to the bottom of the panel.

### Website (clashlegends.com)

- **Watch the whole war play out on a map.** The **Chronicle** of a finished game now opens with the game's own map and **replays it turn by turn** - terrain, every city in its owner's colours, armies standing where they stood, markers where the great battles fell, and a line tracing each army's march from the hex it left. Press play, or drag the scrubber to any turn. Pan, zoom, toggle the layers, hover anything to read it, and every turn heading has an **on the map** link that takes you from the story straight to that moment.
- **My War: your own house's story.** Pick a house above the replay and the board becomes its war - its cities, armies and marches stay full strength while the rest of the world fades to a wash, drawn larger so you can pick them out on a crowded board. A readout follows what it held each turn - cities, forces, troops - and **Follow** keeps it in view as the turns run. Territory is shaded by the nearest city, so you can watch a realm swell and shrink.
- **New records in the Hall of Fame.** A capital put to the torch now **names the house that did it**, and a new **Put to the Torch** record tracks it.
- All of this is built from the games you have already played, so **every finished game already has it** - nothing to wait for.
- **Sort the open games however you like.** On **Open Games**, click any column heading to sort by it - name, scenario, type, frequency, starting day, max turn, minimum rank, status or open positions. Click again to reverse, and a small arrow shows which column is in effect.
- **Scores now stop counting at turn 50.** Punctorum and the Hall of Fame count only what you earn in a game's first 50 turns. A very long game used to keep paying out score turn after turn, which rewarded playing forever over playing well. Everything up to turn 50 counts exactly as before, the Hall of Fame still shows your true max turn played, and it feeds the seniority order for handing out nations, so a long campaign no longer buys an earlier pick.
- **See for yourself whether the die is fair.** A new **Die Fairness** page on the Links page, open to everyone. Nearly every action is settled by a 1-100 roll against a target the Judge works out; this page lines up every roll ever made, in every game, against how often that die should have succeeded. Chart, table, a plain-language verdict, and you can narrow it to a single game.
- **Your orders and live-game Chronicles stay private.** Turn files and in-progress Chronicles can only be read by the players entitled to see them. The Chronicle of a finished game is unchanged and still open to everyone.

## 14-AUG-2026 - v2.1.916

### Find anything, from anywhere - press Ctrl+P

- Press **Ctrl+P** (**Cmd+P** on a Mac) anywhere in Counselor, or use the new **Find** button on the toolbar, and a search box opens. Type any part of a name, a **hex coordinate**, or an **order**, and press **Enter**: Counselor switches to the right tab, selects the row, and centres the map on its hex.
- It searches **everything you have listed** - characters, cities, armies, magic items, locations, nations, troops, the actions catalogue - all at once. Typing `1122` lists everything standing on that hex. Typing `recruit` lists everyone you have given that order to.
- It also searches **this turn's results**, exactly as each tab reports them - a character's orders, skills and where they went; a city's production; a hex's full report; a nation's rumours and encounters. Something happened and you cannot remember who it happened to? Type a word from the report - `ambush`, `conjure`, the name of a ship - and Counselor lists everyone whose results mention it.
- Several words narrow rather than widen: `targaryen 1122` finds only the Targaryens on that hex.
- The best matches come first: an exact hex, then names, then everything else - so the thing you meant is at the top instead of buried.
- **Up/Down** move through the results without leaving the box, **Enter** jumps, **Esc** closes. Double-clicking a result works too.
- If the row you picked was hidden by the **Filter by** box on its tab, Counselor clears that box so you land on it. Rows excluded by the tab's **List** dropdown (for example a tab showing only your own) are not searched - switch that dropdown to **All** to reach them.

## 12-AUG-2026 - v2.1.915

### Two crashes fixed

- **Open with nothing selected.** Clearing the file name box in the Open dialog and pressing **Open** anyway would **crash the client** instead of simply doing nothing. It now stays put and waits for a real file.
- **Battle Simulator on an empty hex.** Pressing **Simulate** on a hex that holds **no city** would **close Counselor** the moment you pressed the button. The simulation now runs: with no city there is no defending nation, so no diplomatic attack modifier applies and the sliders drive the what-if exactly as before. Running a simulation with only **blank armies** in the list (added from the toolbar but never given troops) no longer crashes either.

## 10-AUG-2026 - v2.1.914

### Order costs update as you type them again
- **Total orders cost** and **Forecast Balance** only refreshed when you opened the turn - entering an order left them unchanged until you reopened. They now update on every order you save or clear, as intended. Thanks to the player who reported it.

### Army sizes read as words again
- The **Size** column on the Armies tab briefly showed a bare number (1-5) instead of **Vast army**, **Small navy**, **Huge garrison**. The wording is back, and the column still sorts by real size rather than alphabetically.

### Sorting a table no longer closes the client
- Clicking a column header to sort could **crash Counselor** while the map was still setting itself up. Fixed.

### Website (clashlegends.com)
- **Game instructions sit beside the sign-up form.** On the **Sign Up** page a game's instructions now appear in their own column next to the nation picker instead of stretched across the top, so you can read what makes the game special while ordering your preferences. On a phone they stack, instructions first.

## 09-AUG-2026 - v2.1.913

### New places on the map will not break your client any more
- When we add a new landmark to a scenario, older Counselors used to **fail to open the turn file at all** - every new site was effectively a forced upgrade. Now an unrecognised site simply draws as a **generic marker**, and Counselor tells you once that your version predates it. Your map keeps working; update when it suits you.

### The legend now explains the landmarks
- The **Map legend** never covered landmarks - eight icons appeared on every map with nothing to identify them. They are all listed now, along with the **Weirwood** and the generic marker for a site your build does not know yet.

## 07-AUG-2026 - v2.1.912

### Numbers you can read at a glance
- Every whole number in every table now uses **thousands separators** (123,456), so a six-figure treasury no longer has to be counted digit by digit.
- **Negative numbers are tinted red** wherever they appear - upkeep, losses, order costs, a forecast in the red - using the same palette as the city loyalty colours, in both light and dark themes.

### Finances and Nations tables, reorganised
- Both tables now read in a deliberate order: **who they are** first on the Nations tab, **money** first on Finances. Same facts, arranged for what you go to each tab to do.
- On the **Finances** tab the resource columns now show **what selling them would fetch** at current market prices - the same figure the Market sub-tab totals - instead of a unit count, so every column on that tab is gold. They are marked **Food $**, **Leather $** and so on, so a price is never read as a quantity.
- The turn-0 **startup package points** column now sits right after the nation name while you are spending them, and no longer appears on Finances.

### See what your orders will cost, as you enter them
- The **action's cost** readout in the top right now always reports **your own nation**. It could previously show an **ally's** total instead - whichever order set was loaded last - which was misleading when checking your own spend. If you hold more than one nation it shows the costliest.
- The nations table on the **Finances** tab now shows **Total orders cost** and **Forecast Balance** next to your treasury. Both are right **as soon as a turn or an orders file is loaded** (they used to show zero for every nation until you clicked away and back), and both **update the moment you save or clear an order**.
- Treasury still means the gold you hold **right now**. The forecast balance is the same bottom-line number as the **Next turn forecast** panel: your gold plus revenue, minus upkeep, minus what your orders commit.

### Do it again: bring back last turn's orders
- A new button in the actions panel fills a character's **empty action slots with the orders it ran last turn**, so a turn that mostly repeats itself no longer has to be typed from scratch.
- It **never touches an order you have already entered** this turn, and it skips anything that is no longer available to that actor - it tells you how many it filled and how many it skipped.
- The orders come back **exactly as you sent them**, targets and all, so check them before submitting: a destination you already reached, or a target who has since died, is yours to correct.
- **Cities too, from your next turn onwards** - in games that give cities their own orders. City orders only started being recorded this week, so the button stays greyed out on a city until a turn has run since.

### Typing a troop quantity no longer crashes the client
- Entering a number in the **troops quantity** column and then clicking away could **close Counselor outright**, losing anything unsaved. The out-of-range warning was being raised while the table was still closing the cell you had typed in. It now waits for the cell to close and keeps your entry open until you answer.

### Website (clashlegends.com)
- **My Games loads quickly again** - it was getting slow, and could fail to load entirely, for players with a long match history.
- **Every game you have ever played** now appears under **Past games**, not just the ones that made a leaderboard. Older campaigns and short games that used to be missing are back, each with its nation and final turn.

### Next-turn costs are no longer doubled
- The **next-turn forecast** could show **every order's cost twice** (and the gold figure in the status bar with it), so a turn looked far more expensive than it was. It happened whenever the same orders were read in more than once: loading an orders file over the set you already had open, or opening a turn with **team orders** on where two files carried the same nation. Your orders themselves were always correct and were never charged twice by the Judge - only the forecast was wrong. Fixed.
- The forecast now also **stays on the nation you have selected**: saving an order for another nation (a teammate's, or one you send on behalf of) no longer swaps the panel to that nation's numbers.
- **Gold decay and the final total** are now always shown in the forecast, instead of disappearing whenever you had no orders entered yet.

## 04-AUG-2026 - v2.1.911

### Auto-confirm an order when you pick its hex from the map
- A new **optional** setting: when you use the **click-the-map** button to set an order's target, and that order only needs the hex (like moving a character), Counselor can **save the order and jump to the next one automatically** - no need to press the confirm button. One click on the map and you're done.
- It's **off by default** - turn it on in **Settings** ("Auto-confirm order on map hex-pick") if you'd like the quicker flow.
- It only kicks in when the hex is the order's **only** field. Orders with more to fill in - a resource transfer, or naming a new city at a location - still wait for you to finish and confirm as usual.
- Thanks to the player who suggested it!

### Incomplete orders no longer slip through
- If an order needs a **target hex or city** and it's left blank (for example after ticking **ALL**), Counselor now **stops the save and tells you**, instead of quietly accepting a broken order that the Judge would only reject later.

### Website (clashlegends.com)
- **Relive your finished games:** every finished game now has a public **Chronicle** - a turn-by-turn saga capped with a Hall of Fame - reachable from **My Games** (next to each past game) and linked in your final turn-results email.
- **Order receipts are now optional:** turn the "orders received" email on or off under **Order handling** on **My Config**.
- **My Games upgrades:** each **past game** now shows its **result** (who won, your final rank); the team and own-nation order lights list **when each order set arrived** (and who sent it, on an on-behalf submission); and the **CC list** is now an inline box you edit right there.

## 28-JUL-2026 - v2.1.910

### Sending orders works again
- **Submitting orders, signing in to fetch your token, and the orders-synced light all work again.** From the evening of 27-JUL every one of them failed with a **"403 Forbidden"** message. Nothing was wrong with your orders, your login or your turn file - the website's host tightened a web-server rule that rejected the way Counselor packages what it sends, and the request was turned away before the site ever saw it. Counselor now packages it the way the rule expects.
- **Please re-send any orders you submitted during the outage.** Nothing that failed with a 403 ever reached the site, so those turns still need sending.
- This affected **every player**, on every version - so if a teammate is still seeing 403s, point them at this update.

## 24-JUL-2026 - v2.1.909

### See your allies' plans, right on the map
- Click an **allied character** - or an allied **city** or **nation** - and you now see their orders the same way you see your own: **army movement paths and destinations drawn on the map**, and the **full action details** in the orders panel (including long ones like magic-item transfers). Ideal for coordinating a team turn or checking a plan before the deadline.
- It's **strictly view-only**: you can follow along and read every detail, but you can never change or submit another player's orders - by accident or otherwise. Your own actions stay fully editable, exactly as before.

### Faster order submission
- **Submitting your orders is now much faster.** Counselor confirms the moment your orders are accepted - watch for the green **"orders synced"** indicator - instead of waiting while the confirmation email is built and sent. Your **receipt email now arrives a few minutes later** (usually within **5 minutes**), sent once **the Judge has actually registered your orders**, so it is a stronger "the Judge has them" guarantee. It still lists your orders and attaches your turn file.

### Website (clashlegends.com)
- **Plus-addressed emails now accepted.** Addresses with a **`+` tag** (like `you+clash@gmail.com`) now work at signup and in the **My Games** CC list.

### Counselor is open source
- Counselor is free and **open source**, and now has a proper project page with screenshots, a feature tour, and full download and build instructions. Take a look, report a bug or suggest a feature, and if you enjoy the client a **GitHub star** genuinely helps: [github.com/clashoflegends/counselor](https://github.com/clashoflegends/counselor).

## 23-JUL-2026 - v2.1.908

### Point any order at the map
- The **click-the-map** button now works for **coordinate and hex targets** too - movement, spells, and any order that asks for a location. Hit the map button, click the hex, done. Combined with the city pickers from the last update, you can now aim almost any order straight from the map - or type a name or coordinate to filter the list instead of scrolling hundreds of entries.

### Website (clashlegends.com)
- **The wild lands have teeth now.** Barbarians mass on the borders they share with real players, press the nearest threats first, scale to the size of the world, and now build docks to reach once-untouchable island nests. Watch out for those raiders.

## 22-JUL-2026 - v2.1.907

### Easier city targeting in orders
- Choosing a city in an order (like resource transport) is far quicker: **type part of the name OR the coordinate** to filter the list, flip the **sort between name and coordinate**, or just **click the city on the map**. No more scrolling hundreds of names to find a hex you already know. (Thanks to the player who suggested it.)

### Windows portable: antivirus-safe launcher
- The Windows portable download now includes **run-portable.bat**. If your antivirus wrongly flags or deletes **Counselor.exe** (a known false positive on the unsigned launcher), just double-click **run-portable.bat** instead - it starts Counselor using the bundled, code-signed Java runtime. No reinstall and no separate Java install needed.

## 21-JUL-2026 - v2.1.906

### Fixes
- Fixed a rare colour-smear glitch where a tinted cell's colour could bleed onto other cells in a table when scrolling, sorting, or changing a filter (seen in the order **Difficulty** column).

## 21-JUL-2026 - v2.1.905

### See which cities are in trouble at a glance
- The **Cities** tab now colour-codes loyalty: a city in danger of shrinking from low loyalty shows **red** (critical) or **amber** (at risk), so you can catch problems before you lose population.
- The **loyalty-change** column is colour-coded too - **green/blue** when a city is gaining loyalty, **red/amber** when it's slipping - so one glance tells you where things are heading. Colours adapt to light and dark themes.
- Two new **Cities filters** - **"Loyalty critical"** and **"Loyalty at risk"** - list just the cities that need your attention.

### Settings
- Your **website login** now shows next to your Counselor token, so it's clear which account the client is signed in as.

## 19-JUL-2026 - v2.1.904

### More ways to read the game, from the Victory Dashboard
- **Nation power comparison** - a new radar chart pits **you against your key rivals** (and, in team games, your strongest ally) across gold, income, cities, big cities, key cities, troops, and characters, so you can see where you lead and where you trail at a glance.
- **"What should I grow?"** - a coach-style chart showing your nation on each lever as a share of the **game average**, with the levers that matter for **this game's victory conditions highlighted** - so a new player knows exactly what to build toward.
- **Your momentum** - a rank-over-time chart (1st place at the top) tracing **whether you are climbing or sliding** each turn, with your line highlighted against the pack.

### See your team's whole plan
- The results toolbar now has **My Actions** (your own orders) and **Team Actions** - your whole team's orders in one view (your nations plus any allies whose order files you have loaded into the same folder). Handy for coordinating and reviewing the team's plan before the deadline.

### Settings
- **Reset to Defaults** - a new button in the Settings dialog restores every Counselor setting to its default in one click. (It clears your saved config, including your upload token, which you can re-fetch from the website.)

### Smaller touches
- **Safer duels & assassinations** now also keep **your own nation** out of the target list (previously only allies were hidden) - so only valid enemy targets show. Tick **ALL** to override for a betrayal.
- **Victory Point history** turn labels no longer collapse to "..." on long games - the turns are always readable now.

### Website (clashlegends.com)
- **New: Order Statistics** (under Statistics) - **roll fairness** charts your dice spread against the whole player base with a normal-range band, and **success-by-order-type** shows how often your assassinations, thefts, spells and more land, this game vs your whole career - separating skill and target choices from luck.
- **Send turn copies to more inboxes** - add up to 3 CC email addresses per nation on My Games (results and receipts).

## 17-JUL-2026 - v2.1.903

### New: the Victory Dashboard - your lay of the land
- A new **Victory Dashboard** (the target button on the results toolbar) shows at a glance **how this game is won and how close each side is**. It reads the game's active victory goals and tells you, in plain language, **where you can push for a win and where you are at risk**.
- Each goal gets a **gauge** with a blue **win zone** and an amber **defeat zone**, so you can see how close victory or defeat is, plus the exact gap (for example "you 2204, +1397 to win").
- It covers every goal in play: **Score, Conquest, Domination, Battle Royale, Supremacy, Capitals, First Blood, King of Kings**, the **turn-limit** standing, and, in Fire & Dragons, **Dragonlord** (hold every living dragon).
- The dashboard stays open while you browse your turn and the map, and it closes on its own when you open a different game.

### All your graphs in one place
- The dashboard is now the **hub for the graphs**: open **Victory Points per nation**, **Key cities**, **Victory Point history**, and **Battle Royale** charts right from its toolbar.
- **Victory Point history** now highlights **your nation**, draws **your side solid and rivals dashed**, and has a **"% share"** toggle to see relative standing over the whole game.

### Smaller touches
- **Set your upload token from Settings** - a new **"Fetch from website..."** button grabs your Counselor token with your website login, no copy and paste.
- **One-click autoload** - a button in Settings sets the currently open file as your autoload.
- **"All big cities" filter** on the Cities tab.

### Website (clashlegends.com)
- **Request a multi-nation game** - the **Request New Game** page can now let players ask for **more than one nation** at sign-up.
- **Fairer games** - new behind-the-scenes fair-play tools give the GM Team a complete view across games to catch **multi-accounts and ghost accounts**. Play straight and you will never notice; try to cheat and we can see everything.

## 09-JUL-2026 - v2.1.902

### If a crash might already be fixed, we'll tell you
- If Counselor hits an unexpected error and a **newer version is available**, the exit message now says so - there's a good chance the issue is already fixed in the new release - with a link to update and a one-click **Update now** where supported. Staying current is the best fix for most crashes.

### Website (clashlegends.com)
- **Your game emails, now in your language** - turn results, new-game welcomes, and missing-orders reminders now arrive in the language you choose in **My Config** (English, Português, Español, Italiano, Català), not just the website.

## 07-JUL-2026 - v2.1.901

### Stability: several crashes fixed
- Fixed a crash opening the **Key City / Domination** points chart.
- Fixed a crash setting a **diplomatic relationship** when no other nations were known yet.
- **Copy** no longer crashes when another program is momentarily holding the clipboard - it retries, and if it still can't, shows a quick message instead of failing.
- Fixed a crash when **saving orders** under a very short file name.
- Fixed a slow **memory build-up** when opening many turns in the same window without restarting, and raised the memory ceiling - together these stop the rare out-of-memory crashes on long sessions.

## 05-JUL-2026 - v2.1.900

### Stand-by orders for your team
- Open a **teammate's turn** and you can now submit a **stand-by set** - the Judge runs it **only if they don't send their own orders** that turn. A safety net so your team never misses a turn. It's offered only when you're submitting for someone else and their turn file supports it, and they must opt in on the website first. Handy checkbox to **not ask again this session** once you've chosen.

### Order-status light now reliable
- The **"orders sent?"** indicator now shows the correct state as soon as you open a turn (it could previously stay grey until you re-opened the file). The **Submit** button echoes that same colour and gives a gentle pulse when your orders are ready to send.

### Clearer submit confirmations
- After sending, Counselor now tells you exactly what happened: a normal submit, one **on someone's behalf** (naming whose orders), or a **stand-by** set. If a stand-by is turned down, you see the site's actual reason instead of a generic error.

### Under the hood
- Order uploads no longer hang if the connection stalls - they time out cleanly and tell you, instead of spinning indefinitely.

### Website (clashlegends.com)
- **Stand-by orders** support, and clearer order-receipt emails that say how the orders arrived and copy both players on an on-behalf submit. See the website's What's New for details.

## 04-JUL-2026 - v2.1.899

### Fixes
- **Troops** tab: the per-terrain **Attack / Defense / Movement** breakdowns no longer come up empty.

### Fire & Dragons (coming soon)
- Groundwork for two new dragon commands in the upcoming **Fire & Dragons** variant: **Fly on Dragonback** (soar across the map carrying your dragon, far beyond a normal march) and **Dragonfire Ultimatum** (a dragonrider demands an undefended enemy city bow the knee - or burns its walls down).

## 04-JUL-2026 - v2.1.898

### Smoother turn loading
- Fixed a crash that could stop certain turn results from opening.
- If a turn file was made by a **newer Counselor than yours**, the message now says exactly that and points you to the update, instead of a vague "wrong version" notice.

## 03-JUL-2026 - v2.1.897

> **Please update.** This version is required to open turn files produced by the current server. If you're on an older Counselor and a new turn won't open, updating fixes it.

### See your characters at a glance
- The **characters table** now has a **Gender** column, so you can tell your commanders, agents and emissaries apart more easily.

### Safer duels & assassinations
- Orders like **duel** and **assassination** now **hide your allies** by default, so you can't accidentally target a friend. Need to betray one? Tick **ALL** to reveal every possible target.
- The **ALL** checkbox now **clears itself after each order you save**, so it can't quietly stay on and catch you out on the next action. (If you'd rather it stay ticked, set `MaintainOrdersAllChecked=1` in your config.)

### Copy anything
- **Copy & paste now works everywhere** - right-click any text (reports, order details, dialogs) for a Copy/Cut/Paste menu, or just use Ctrl+C.

### Website (clashlegends.com)
- **Auctions:** sending a character to *find out the bids* when **nobody has bid** now completes normally - your character still trains and the usual cost applies - and reports that the field was empty. Empty is useful intel, not a wasted order.
- Improvements to **wild dragon** behaviour.

## 29-JUN-2026 - v2.1.893

### Counselor can update itself
- **One-click updates that actually install.** When a newer version is available, clicking the update notice now does the right thing for your build: the portable (JAR) and macOS builds **install the update for you** and apply it the next time you start Counselor; the Linux and Windows-portable builds download it and open the folder; the Windows installer opens the download page. Updates **never restart Counselor on their own**, so an update can't interrupt orders you haven't sent, and the previous version is kept until the new one is verified - a failed update rolls back instead of breaking your install.

### Know whether your orders are in
- **New "orders sent" indicator** in the status bar (bottom-right). At a glance it tells you whether the orders open in Counselor match what the server already received (green), whether you have changes you haven't sent yet (amber), or that it can't tell right now (grey) - and reminds you if you still need to set your upload token (red). Hover for details.

### Smaller touches
- The **About box** now shows which build you're running (installer, portable, macOS, etc.).
- Fixed a stray empty `counselor.log` file being left next to your turn file when opening it by double-click.

### Character portraits that keep themselves current
- **Portraits now update on their own.** Counselor notices when a newer portrait pack is available and offers it with a single click - or fetches it quietly in the background if you switch on the new **Auto-download portrait updates** option in **Settings**. Fresh character art (including the latest Fire & Dragons cast) now arrives without you hunting for a download.

### Fire & Dragons
- **Army banners for the Blacks and the Greens** now appear on the map, so the rival Targaryen factions are easy to tell apart at a glance.

## 27-JUN-2026 - v2.1.891

### See the whole map at a glance
- **New Map Legend.** A **Legend** button on the map toolbar (next to Display Portraits) opens a handy key to every map symbol - terrain types, settlement sizes (camp to city), fortifications (tower to citadel), capitals, ports and docks, roads, rivers, bridges, fords and landings, plus armies, fleets, characters, magic items, gold mines, combat and movement paths. It floats beside the map so you can keep it open while you plan.

### One-click updates
- **Counselor can fetch its own update.** When a newer version is available, the update notice is now clickable - Counselor downloads the right installer for your system and opens the folder so you can run it.

### Your personal upload token
- **Order uploads now carry your personal token**, so the game master knows they came from you. The first time you submit, Counselor sets it up - fetch it with your website login, or paste it from the website - and you can view or change it anytime under **Settings** or on the website's **My Counselor Token** page.
- **Please upgrade:** from **July 1** you will need this version (or later) to upload orders. Older Counselors will be turned away.

### Website (clashlegends.com)
- **My Counselor Token page.** View, copy or regenerate your upload token on the website (linked from **Links**) - handy if you ever need to reset it.

## 24-JUN-2026 - v2.1.886

### Smoother map
- **No more jumping around when you click through armies.** Selecting an army now gently centres the map on its hex (only when it is off-screen) instead of flashing to the corner and back.
- **The map remembers your overlays.** Your **Scouts** and **Army-path** toggle choices now persist between sessions (and the Scouts button no longer just mirrors the Fog button).
- **Keyboard zoom in clean 10% steps.** **Ctrl/Cmd +** and **-** zoom the map in fixed 10% increments, **Ctrl/Cmd 0** resets to 100%, and the wheel still zooms smoothly. On macOS this is **Cmd** (and it no longer clashes with the system screen-zoom gesture).

### Sharper in dark mode
- More crisp, theme-aware icons: the order-tab buttons (OK / clear / repeat / detach / help), the pop-out detach buttons, and the Battle Simulator.

### Website (clashlegends.com)
- **The site now speaks your language - for everyone.** Portuguese, Spanish, Italian and Catalan are out of beta and live for all players; pick yours in **My Config** and it applies right away.
- **Quick links on the home page.** The Links (Counselor downloads, guides, change logs, Request a Game, My Connections) now also sit in a table at the bottom of the home page.

### In the forge - coming soon
- **GOT: Fire & Dragons** - a brand-new Game of Thrones scenario is taking shape: the age of the Targaryens, dragonfire over Westeros, and a world rebuilt for those bold enough to ride. We are crafting it now - watch the New Games list for the call to arms. The age of fire is coming.

## 22-JUN-2026 - v2.1.884

### New nation power: Relocate Capital
- A new **Startup Package** you can buy at the very start of a game: **move your capital** to one of your own large cities (a burg or metropolis). Pick the destination city; the move happens before the turn runs and is announced to the other nations. (Game of Thrones scenario.)

### Map and navigation
- **Zoom with the keyboard:** **Ctrl +** and **Ctrl -** now zoom the map (alongside Ctrl+wheel), handy on laptops and trackpads.
- **Double-click to jump to the map:** double-click any row in a data table (a character, city, army...) and the map centres on that hex.
- Clicking hexes **while zoomed** now lands on the hex you actually clicked (fixed an edge-of-hex off-by-one at fractional zoom).

### Your tables, your layout
- Counselor now **remembers your sort order and column widths** for each table between turns, and **reopens on the tab you were last using** instead of always jumping back to Characters.

### Website (clashlegends.com)
- **New My Connections page:** a personal map of the players you have shared games with - **green** lines for people you have mostly teamed with, **red** for opponents, thicker lines for more games together. Find it on the **Links** page.

## 20-JUN-2026 - v2.1.882

### Much faster startup
- Counselor now **opens your game about 3x faster**. We removed a slow image-loading step at launch, so you reach your turn in a few seconds instead of waiting.

### Zoom out to see the whole map
- The map can now **zoom out below 100%** (hold **Ctrl** and scroll down), so you can fit a whole large map on screen instead of only zooming in. **Ctrl+0** snaps back to **100%**.
- Counselor now **remembers your zoom for each screen**, so docking a laptop, switching monitors, or changing resolution keeps the right zoom on every display.

### Cleaner toolbar and map
- The **toolbar icons** are now crisp and adapt to light and dark mode.
- The **distance bubbles** on the map (range, march, sail) are sharp at any zoom and repaint faster.

### Copy and export from any table
- Right-click **Copy** and **Export to CSV** are now available on **every table** in Counselor, including the World Builder and the Battle Simulator.

### Easier updates
- When a newer version is available, the **About box** now shows a **download link** so you can grab it in one click.

### Website (clashlegends.com)
- **The site now speaks your language (Beta):** Portuguese, Spanish, Italian and Catalan across the menus and player pages, including the Statistics charts. Turn it on with the new **Update channel** setting in **My Config** (choose Beta), and pick your **language** there too. On the Beta channel your email notifications arrive translated as well.
- **Clearer team set-up:** the **Sign Up** page now walks teams through joining in four quick steps (everyone signs up, one player names the team, invites teammates, and they Accept right on the page), and **Request a Game** explains how teaming works.

## 18-JUN-2026 - v2.1.881

### Zoom fixes & polish
- Fixed the **right-click action menu while zoomed in**: the bubbles now scale and sit correctly over the surrounding hexes at any zoom, their labels are bolder and easier to read, and they clear properly when you zoom again.
- The **selected-hex outline** now stays **sharp** when zoomed instead of looking pixelated.

### Website (clashlegends.com)
- **Set your preferred language** in **My Config** (English, Portuguese, Spanish, Italian, Catalan), shown with a flag - and Counselor sets it for you automatically on your next upload.
- **Game-request notifications:** opt in to an email when a moderator **approves** or **cancels** your game request (or it auto-expires). Off by default; toggle it on **My Config** or **Request a Game**.

## 17-JUN-2026 - v2.1.880

### Zoom the map
- The map can now be **zoomed**: hold **Ctrl** and scroll the mouse wheel to zoom in and out, and **Ctrl+0** snaps back to the default. A small badge shows the current zoom level while you adjust it.
- On **large / high-resolution screens** the map now starts at a comfortable size automatically (and remembers your choice) instead of looking tiny and hard to read.

### Update notifier fixed
- Counselor again **reliably checks for new versions** and lets you know when one is available.

### Website (clashlegends.com)
- **Manage your game requests:** the **Request a Game** page now lists **your pending requests** with **Edit** and **Cancel** buttons, so you can tweak or withdraw a request before a moderator approves it.

## 16-JUN-2026 - v2.1.879

### A fresh new look
- Counselor got a **modern visual makeover** - cleaner, flatter, and easier on the eyes, while everything stays exactly where you expect it.

### Pick your theme - including Dark mode
- New **Theme** picker in **Settings**: choose **Modern (light)**, **Modern (dark)**, your **System default**, or the classic **Cross-platform** look. **Dark mode** is now fully supported end to end - the info bar, character tables, map, and action counter all adapt so everything stays readable. (Pick a theme, then restart Counselor to apply it.)

### Title bar that matches Windows
- Counselor's **window title bar** now follows your **Windows light/dark setting**, just like your other apps - no more lone light title bar when the rest of your desktop is dark.

### Website (clashlegends.com)
- **See when you sent your orders:** your **My Games** cards now show the **date and time of your last order upload** (in GMT), right next to the status light.
- **Friendlier emails:** deadline reminders, order receipts, and invites got a warmer, clearer rewrite.

## 15-JUN-2026 - v2.1.878

### Less interrupting, more informative
- Confirmations no longer pop up a window you have to click away. Messages like **orders submitted**, **a new version is available**, and **your actions are ready to send** now slide up as a brief notification at the **bottom-left** and fade on their own - nothing blocks what you're doing. (Errors still stop you, as they should.)

### Reopen a recent turn faster
- New **Recent** button beside Open Results: drop down your **recently opened turn files** and reopen one in a click - no more digging through folders every turn.

### Feedback while a turn loads
- Opening a big turn file used to look frozen for a second or two. Now an **"Opening…" overlay** shows while it loads, so you can see it's working.

### Smoother and more reliable
- The character-portrait download is more robust - it no longer hangs if the server is slow or unreachable.
- Counselor's log now **rotates daily**: if the GM ever needs your log to track down an issue, today's is a single, easy-to-find file.

### Website (clashlegends.com)
- **Play again in one click:** finished games now have a **Rematch** button on your My Games page.
- **Final standings** for every finished game - ranking by victory points, winner flagged.
- **Get notified when a game opens:** opt in (My Config) to email alerts when a public game opens, hits 50% full, or needs just one more player.
- **Team up with invitations** - no more shared team passwords; invite teammates from the player list and they accept with one click.
- **Deadline reminders** are now opt-out per player (My Config), and deadlines and the My Games countdown are clearly shown in **GMT**.
- The order-punctuality chart is cleaner - paused games no longer skew it.

---

## 12-JUN-2026 - v2.1.877

### Make the map easier to read
- You can now **choose your own colors** for the Barbarian and Unknown nations on the map. Their default white and grey can be hard to tell apart - especially for colorblind players - so set whatever stands out for you. It's under **Settings** (Barbarian Color / Unknown Color), and the map updates right away.

### Updating is smoother
- Installing a new version now reliably replaces the old one, instead of sometimes leaving you on the previous build.
- **Mac:** there's now a dedicated build for Intel Macs, plus a double-click launcher for the portable version (no Terminal needed).
- The installation guide now spells out what each download needs - and the right Java to grab for your Mac.

### Little things
- The window title always shows which turn file you have open, even when you open it by double-clicking the file.

### Website (clashlegends.com)
- The Statistics page now shows the **share of players by nationality** across the community.

---

## 10-JUN-2026 - v2.1.1

### Export any list in one click
- Right-click any list (characters, armies, cities, orders, and the rest) to **copy it to the clipboard with column headers** - paste straight into a spreadsheet or email.
- Or choose **Export to CSV...** to save the list as a file you can open in Excel. Counselor suggests a filename (based on your game) and lets you pick the folder. Accented names come through correctly, in any language.

### See how hard each order is
- Saved orders now have a **Difficulty** column, color-coded by level: red = hard, yellow = average, green = easy or automatic, blue = varies. A quick way for newer players to learn which orders are reliable.
- Don't want the colors? Turn them off under Settings.

### Smoother on Windows
- Fixed a Windows display glitch where panels could smear, go blank, or appear doubled after opening and closing a dialog. The screen now redraws cleanly.

---

## 09-JUN-2026 - v2.0.8

### Faster, smoother submitting
- Submitting your orders no longer freezes the window. A spinner shows while it uploads (it can take a few seconds), and the app stays responsive.
- New option to save orders without the file dialog: turn on "Save orders without asking" in Settings and Counselor writes the orders file with the standard name, right next to your results file.

### Stay up to date
- Counselor now checks for a newer release on startup and tells you in the status bar and title bar when one is available.
- The window title now shows the game file you have open, so it's easy to tell windows apart.

### Nicer to look at and to run
- The splash screen is back on every download type (installer and portable), so you get feedback during the (sometimes slow) first load.
- The hex icon now appears on every window, including Hex View, About, and the floating order/help windows (no more generic Java cup).

### More reliable
- Opening a damaged or incompatible turn file now shows a clear message instead of crashing, and the details are saved to the log so the GM can help.
- A crash when opening certain files (with the "Owned" default filter) is fixed.

### Better language support
- All on-screen text was spell-checked and proofread.
- Portuguese, Spanish, and Italian translations are now complete (many previously-untranslated screens are now in your language).
- Catalan is now available. Pick it in Settings under Language.

### Website (clashlegends.com)
- Request your own game: supporters and seasoned players can now request a new game from a form: pick a base game, adjust the settings, and submit. The GM team is notified and reviews it. You can even choose your own password!
- Multi-nation games: games can now let a player run more than one nation, with a sign-up field for how many you intend to play.
- More statistics: new player and community charts, plus a refreshed stats area.
- Behind the scenes: faster, safer order uploads and better crash diagnostics so issues get spotted and fixed quicker. Nothing you need to do.

---

## 07-JUN-2026 - Major Update

This is the biggest update to Counselor in many years. Here is what changed for you as a player.

---

### Richer city results

The City results tab now shows much more detail at a glance:

- Changes in loyalty, population size, fortifications, and resources are now displayed clearly, so you can track what happened to each city without guessing.
- Encounter messages from events in and around cities now appear in the results.

### Resource transport on the map

The map now draws the routes and icons for resources being transported between cities, giving you a clear visual of what is moving and where.

### Gameplay fixes

- **Supremacy victory condition** - the victory points graph no longer counts Barbarians and White Walkers as enemies, which was inflating the score incorrectly.
- **Scenario-aware upkeep** - city and character upkeep costs are no longer shown in scenarios that do not use them, such as War of Dwarves and Orcs. The panel now shows only what is relevant to your game.
- **Graphs restored** - the victory condition graphs are back.

### Easier to install

Counselor now comes with five download options to fit every situation. Options range from a standard Windows installer to a portable version that runs from a USB drive with no Java installation required. See the [Installation Guide](INSTALL.md) for details of each option.

- **Windows installer** - includes Java, creates a shortcut, and registers `.egf` files so you can double-click any turn file to open it directly.
- **Portable options** - run Counselor anywhere, even on a corporate laptop with no admin rights.
- **Mac and Linux** - native installers for macOS and Debian/Ubuntu Linux.

### Open turn files your way

- **Double-click** any `.rr.egf` file on your desktop or in a folder to open it directly in Counselor (Windows installer).
- **Double-clicking** a `.rc.egf` file automatically opens the corresponding `.rr.egf` results file.
- **Drag and drop** a turn file onto the Counselor window to open it. No need to use File → Open.

### Old turn files open correctly

Turn files from games going back 20+ years will open without errors. If you had files that used to crash or show a blank screen, they should work now.

### Player names with accents now display correctly

Names with accents, cedillas, and other special characters now show correctly throughout the game website and in results.

### Stability improvements

- Fixed several crashes that some players experienced in specific game situations. Thom, you should not see crashes anymore.
- Player portraits now download and display reliably.
- Fixed a layout issue in the main data panel where content was cut off or misaligned.
- Counselor now runs on Java 21, which is faster and more stable on modern systems. The installer bundles Java, so you do not need to install anything separately unless you want to.

### Better diagnostics

The log file now includes more detail to help track down problems. If you ever need to report an issue to the game admin, the log will give a clearer picture of what went wrong.

### Try it before your first turn

The installation now includes a set of sample turn files from real past games. Open them to explore the map, review results, and get familiar with the interface before your first real turn arrives.

### About box improvements

**Help → About** now shows:

- Your exact Counselor version number, useful when reporting issues.
- Clickable links to your configuration file and log folder, so you can find them instantly without digging through system folders.

### Website improvements

- Players can now select their country, and a small flag is displayed next to their name throughout the site, in the Hall of Fame, Leaderboard, and other pages.
- Some game statistics are now available on the website.
- A new **Links** page collects useful links in one place: Counselor downloads, the install guide, the changelog, and more.

### Security improvements

Orders are now submitted with an additional per-turn security token, making it harder for anyone to tamper with your uploads. This happens automatically. No action required on your part.

### Known issues

- The Windows installer may show a SmartScreen warning on first download. Click **More info → Run anyway** to proceed. This warning disappears over time as more players download the release.
