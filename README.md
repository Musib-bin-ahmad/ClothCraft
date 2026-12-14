# ClothCraft

Custom shirt design and order management – Java Swing homework (Musib Bin Ahmad, FPP9AH).

## Requirements
* JDK 25 (Swing is part of the JDK)
* Maven 3.9+ (only external dependency: JUnit 5)

## Build, test, run
```
mvn test                      # runs the JUnit 5 tests
mvn package                   # builds target/clothcraft-1.0-SNAPSHOT.jar
java -jar target/clothcraft-1.0-SNAPSHOT.jar
```
In an IDE simply run `com.clothcraft.App`.

## Documentation
`docs/ClothCraft_Documentation.pdf` – requirements coverage, class diagrams, sequence diagrams for UC1–UC11 and the
main functions, and the description of the unit tests. The diagram sources are in `docs/diagrams/*.puml` (PlantUML).

## Using the application
The window has three parts:

* **Left: design editor.** These are the flat sewing-pattern pieces of your shirt (front, back, both sleeves,
  neck rib or polo collar, pockets), each with its real size in cm and a cm ruler.
  * Click a piece to print on it. The **active** piece has a green outline.
  * Click a print to select it. Drag it to move it, and drag a corner handle or use the mouse wheel to resize it.
    The arrow keys nudge it (Shift moves further), and Delete removes it.
  * Double-click a piece, or use the tabs at the top, to zoom in on it.
  * Drop an image file from your computer straight onto a piece.
* **Middle: 3D view.** The shirt is drawn in real 3D, in the "ghost mannequin" style of online shops.
  It has a rounded body, sleeves that grow out of the armholes, a 3D neck rib or folded polo collar,
  stitching, soft folds, studio lighting, and an inside back with a label. All prints are wrapped on it.
  * Click a print on the 3D shirt to select it, and drag it to move it across the fabric. Scroll over it to resize it.
  * Front and back prints **wrap round the side seams**: drag a print past the side of the shirt and it continues
    on the back (and the other way round). The part past the seam is drawn on the other piece in the pattern too.
  * Drag anywhere else to rotate (it keeps turning a little after you let go). Scroll to zoom, and double-click the background to reset.
  * The Front / Back / Left / Right buttons turn the shirt, and Auto-rotate makes it spin.
* **Right: sidebar** with three tabs:
  * **Add:** choose where to print (Front, Back, Left or Right sleeve), upload an image, add text,
    or pick one of 58 built-in graphics (choose their ink colour first).
  * **Layers:** every print, with its piece and printed size. You can change the ink colour,
    bring a layer forward or send it back, delete it, or remove the background of an uploaded image.
  * **Shirt:** sleeves (sleeveless, short, long) and collar as picture cards, pocket, material,
    colour and size (*Find my size* opens the size recommender).
  * The live price and *Add to cart* are at the bottom.
* **Background removal** opens automatically after an upload:
  * *Auto-remove background* clears plain or studio backgrounds in one click.
  * The *Magic* tool removes the area you click.
  * The *Erase* and *Restore* brushes let you paint by hand, which is useful for busy photo backgrounds.
  * Edited images are stored as PNG files in `~/.clothcraft/images`.
* **Top bar and menus:** Undo, Redo, Open, Save and Cart. The menus are File (New, Open, Save, Compare designs,
  Export mockups, Exit), Edit (Undo, Redo, Cut, Copy, Paste, Duplicate, Delete), Arrange (rotate, mirror, flip,
  centre, fit, layer order), Create (AI, design ideas, upload, text, name & number, AI settings),
  Order (Add to cart, Cart, History) and Help (About).
* **Create with AI (Ctrl+G):** describe the design in your own words; ClothCraft writes the prompt (style, colours,
  "plain white background, no mockup" …) and an AI image service draws it. The background is removed automatically.
  Two services can be chosen in *Create › AI settings*:
  * **Pollinations (Flux)**, the default: sign in at enter.pollinations.ai, create a key (`sk_…`) and paste it into AI settings (the old key-free address usually refuses now).
  * **Google Gemini (Nano Banana)**: needs an API key **with billing turned on** – Google gives no free quota for
    image models (the error says `limit: 0`). The key is stored as plain text in `~/.clothcraft/settings.properties`.
* **Copy / paste anywhere:** Ctrl+C / X / V / D on prints; pictures, image files or text copied in other programs can
  be pasted. Selected prints have round duplicate and × buttons, and a right-click menu.
* **Design ideas (Ctrl+I):** automatic layouts and colour variants for the selected print, with 3D previews.
* **Arrange (Layers tab):** rotate (buttons or slider), mirror, flip, centre, fit to the print area; text can be
  arched and get an outline. A **print quality** check shows the DPI of image prints (red when it would look blurry).
* **Colour blocking (Shirt tab, +€2):** sleeves, collar / neck rib, cuffs and the bottom hem strip can each have their own colour (cuffs follow the sleeves unless set; the armhole bands of a sleeveless shirt follow the collar).
* **Name & number (Ctrl+J):** team-jersey personalisation – name across the shoulders, big number, optional chest number.
* **Add to cart with sizes:** quantities for every size in one step; bulk discount for the whole cart
  (10+ shirts 5 %, 25+ 10 %, 50+ 15 %, 100+ 20 %).
* **Inside neck label (Ctrl+L):** a printed ("tagless") label inside the back of the neck with brand, size and
  fabric / care line. Edit it on the *Back – inside (label)* piece like any print; the 3D *Label* button looks into the collar.
* **View menu / 3D toolbar:** pattern and 3D side by side or 3D on top; full 3D view (F11, Esc to go back); Label view;
  Auto (turntable); Reset.
* **Studio tab:** key light angle and brightness, fabric sheen, backdrop colour, turntable and pattern markings
  (grid, rulers, centre lines, sizes). These change only how the shirt is shown, not the design.
* **Print inspector (Layers tab):** width and height in cm (always in proportion), rotation, opacity, *wrap over the
  side seams* on/off, and quick placement: Chest, Left chest, Back, Left / Right sleeve, Label.
* **3D body:** the pattern is laid round the body by arc length (like real fabric), so prints keep their shape up to
  and across the side seams; the inside of each part has that part's colour.
* **Text on the page:** *Add text* (Ctrl+T) puts a text on the shirt and opens a small editor next to it; double-click
  any text (in the pattern or on the 3D shirt) to edit it again. Enter = new line (up to 6 lines), alignment left /
  centre / right, line spacing, bold / italic / capitals. Urdu and Arabic are written right-to-left with joined letters,
  in calligraphy styles **Nastaliq** (Noto, Gulzar), **Naskh** (Amiri), **Kufi** (Reem), **Ruqaa** (Aref) and display fonts.
  The fonts are bundled (SIL Open Font License, see `resources/fonts/OFL-NOTICE.txt`).
  **One word different:** select a word in the text box, then *A+ / A−* (size), *B* (bold) or a colour swatch;
  *Plain* removes it again. Ctrl+Z / Ctrl+Y inside the box undo / redo typing.
* **Stretch:** the small handles in the middle of each side of a selected print stretch it only wider or only taller
  (corners keep the proportions). In the Layers tab, untick *Keep proportions* to type a width and height in cm.
* **Undo everything (Ctrl+Z / Ctrl+Y):** every change to the design – moving, resizing, stretching, rotating, text,
  per-word styles, colours, layers, labels – is one command in the undo history (Command pattern).
* **Rotate handle:** the round handle under a selected print turns it freely, also upside down (Shift = 15° steps).
* **Trim strips in the pattern:** click the neck rib, cuff or hem strip pieces to give them their own colour.
* **Graphics library:** 58 one-colour graphics in Badges, Retro, Streetwear, Nature, Calligraphy (Urdu / Arabic),
  Words and Icons – pick the ink colour first or change it later.
* **Sharpness:** text is drawn at high resolution, the 3D textures have 4 px per shirt unit, and prints are scaled
  down step by step, so prints stay sharp when zooming. (Uploaded photos can only be as sharp as their pixels –
  see the DPI badge.)
* **Save as picture (Ctrl+Shift+P):** saves the shirt as it is turned in the 3D view as one JPEG or PNG (1600 px);
  the file type follows the extension you pick.
* **Export pictures (Ctrl+Shift+E):** mockups of the 3D shirt (front, back, sides, overview) and / or print files
  (every print at 300 DPI of its printed size) as **PNG, JPEG or both**; vector prints also as **SVG**.
  PNG keeps transparency; JPEG is smaller, transparent parts become white.
* **Convert to vector (Layers tab › To vector, or right-click):** traces an image into outlines (choose 1–8 colours
  and the smoothness, with a before / after preview). Vector prints are sharp at any size; with 1 colour the ink can be
  changed later. SVG files can also be uploaded directly.
* Designs are saved as `*.ccd` files. A .ccd file contains copies of its uploaded / AI / vector pictures, so it opens
  with all pictures on another computer too. Open it with *File › Open* (Ctrl+O), by dragging it onto the pattern,
  or by double-clicking it after a one-time setup: **Help › Open .ccd files with a double-click + desktop icon**.
  That links .ccd files to the running program (Windows: `reg add` under `HKCU\Software\Classes`, no admin
  rights; Linux: a desktop entry and MIME type) and puts a **ClothCraft** launcher on the desktop. Run it again if
  you move the project folder. (`register-ccd.bat` / `ClothCraft.bat` do the same from the shell for the built jar.)
  *File › Save* (Ctrl+S) saves into the open file, *Save as* (Ctrl+Shift+S) asks for a new name. The order history is stored in `~/.clothcraft/order-history.ser`.

## Packages
| Package | Contents |
|---|---|
| `model` | `SideSeam` (front ↔ back mapping at the side seams), `ColorZone`, `ClothingItem` (abstract) → `Shirt`, `Sticker` → `TextSticker`, enums (`CollarType`, `SleeveType`, `PocketOption`, `Size`, `PrintArea`), `Priceable`, `DesignModel` + `DesignListener` (MVC listeners) |
| `fabric` | Strategy: `Fabric` interface, `Cotton`, `Denim`, `Linen`, `Silk`, `FabricRegistry` (HashMap) |
| `builder` | `ShirtBuilder` – builds and validates a shirt |
| `service` | `LabelPreset` (inside neck label), `PrintQuality` (DPI), `VolumeDiscount`, `Personalization` (name & number), `DesignIdeas`, `PriceCalculator`, `SizeRecommender` (rule-based, HashMap size table), `DesignValidator`, `PatternSizes` (real cm per size), `BackgroundRemover` (flood fill with colour tolerance) |
| `command` | Command pattern: `Command`, `CommandHistory` (two `Deque` stacks), one command per change |
| `order` | `Cart`, `OrderItem`, `Order`, `OrderHistory` (ArrayList) |
| `persistence` | `SerializationService` – ObjectOutputStream / ObjectInputStream; `ImageStore` – edited images as PNG |
| `exception` | `InvalidDesignException`, `SaveLoadException`, `InvalidMeasurementException` |
| `ai` | `ImageGenerator` (interface), `PollinationsImageGenerator` (free), `GeminiImageGenerator`, `ImageGenerators` (factory), `PromptBuilder`, `AiProvider`, `GenerationException` – only `java.net.http`, no extra library |
| `ui` | Swing: `MainFrame`, `TopBar`, `PatternPanel` (editor), `ShirtCanvas` (3D view) + `ShirtRenderer3D` (software 3D renderer) + `ShirtPainter` (Graphics2D pieces/textures), `SidebarPanel` with `StickerGalleryPanel`, `LayersPanel`, `CustomizerPanel`, `PriceCard`; `BackgroundRemovalDialog`, `ImageUploader`, `CartDialog`, `OrderHistoryDialog`, `SizeRecommenderDialog`, `CompareDialog`, `Theme`, `Toast` |

The `ui` package uses the other packages, never the other way round, so all the
logic is tested without opening a window.

## Design rules (invalid combinations)
* a polo collar cannot be combined with a sleeveless shirt;
* silk shirts can have at most one pocket;
* at most 12 prints (graphics + text), each inside its print area; text at most 120 characters in up to 6 lines;
* a sleeveless shirt cannot have sleeve prints.

## Price formula
`(12 + collar + sleeves + pocket) × fabric multiplier × size factor + 2.50 per layer (+ 2.00 for colour blocking)`

The cart and orders subtract the bulk discount (`VolumeDiscount`) from the sum of the lines.

| Option | Extra | | Fabric | × | | Size | × |
|---|---|---|---|---|---|---|---|
| Round / V-neck / Polo | 1.00 / 1.50 / 3.00 | | Cotton | 1.0 | | S, M, L | 1.0 |
| Short / Long sleeves | 2.00 / 4.00 | | Linen | 1.3 | | XL | 1.1 |
| Left chest / Both pockets | 1.50 / 3.00 | | Denim | 1.4 | | XXL | 1.2 |
| | | | Silk | 2.0 | | | |

## Differences from the specification (details only)
* The shirt color is stored as an RGB `int` instead of `java.awt.Color`, so the model has no GUI dependency.
* `Fabric.paintTexture(Graphics2D, …)` uses AWT (not Swing), so the fabrics stay testable headless.
* `Compare designs` (optional UC11) is implemented under the File menu.
* Extras beyond the specification: prints on the back and the sleeves, a real 3D view (own software renderer,
  no extra library; prints can be moved directly on the 3D shirt), background removal for uploads, text layers, ink colour per print, layer order,
  the pattern editor with real measurements, drag & drop of image files, AI image generation, copy & paste,
  design ideas, rotate / mirror, text effects, print-quality check, colour blocking, name & number, size breakdown
  with bulk discount and mockup export (ideas taken from print-on-demand shops such as Printify and Nike By You).
* Prints are edited on the flat pattern pieces (left panel); the shirt preview (`ShirtCanvas`) is now the 3D view.
  Sleeves and collar are chosen with picture cards and size with buttons; material is still a `JComboBox`.
