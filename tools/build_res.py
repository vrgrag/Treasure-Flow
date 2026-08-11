"""Turns the raw Treasure Flow artwork in /assets into Android resources.

Every source image is a 768x1376 generator frame, so each sprite is trimmed to
its own alpha bounds. The "*_Set_*" frames hold several sprites on one canvas;
they are separated by flood filling a downscaled alpha mask, which keeps the
pass fast enough to re-run on every art update.
"""
import os
import shutil
from collections import deque

from PIL import Image, ImageEnhance, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RAW_ART = os.path.join(ROOT, "assets")
RES = os.path.join(ROOT, "app", "src", "main", "res")
PICS = os.path.join(RES, "drawable-nodpi")
SOUNDS = os.path.join(RES, "raw")
LAUNCHER = os.path.join(RES, "mipmap-xxxhdpi")

VISIBLE = 20
MASK_WIDTH = 128


def make_folders():
    for folder in (PICS, SOUNDS, LAUNCHER):
        os.makedirs(folder, exist_ok=True)


def open_art(file_name):
    return Image.open(os.path.join(RAW_ART, file_name)).convert("RGBA")


def trim(image, margin=3):
    box = image.getbbox()
    if box is None:
        return image
    left, top, right, bottom = box
    return image.crop((
        max(0, left - margin),
        max(0, top - margin),
        min(image.width, right + margin),
        min(image.height, bottom + margin),
    ))


def store(image, name, limit, quality=88, flatten=False):
    if limit and max(image.size) > limit:
        factor = limit / max(image.size)
        image = image.resize(
            (max(1, round(image.width * factor)), max(1, round(image.height * factor))),
            Image.LANCZOS,
        )
    target = os.path.join(PICS, name + ".webp")
    if flatten:
        sheet = Image.new("RGB", image.size, (24, 46, 34))
        sheet.paste(image, mask=image.split()[3])
        sheet.save(target, "WEBP", quality=quality, method=6)
    else:
        image.save(target, "WEBP", quality=quality, method=6)
    print("   %-24s %sx%s" % (name, image.width, image.height))


def sprite_regions(image, wanted):
    """Bounding boxes of the separate sprites drawn on one sheet."""
    scale = MASK_WIDTH / image.width
    mask = image.split()[3].resize(
        (MASK_WIDTH, max(1, round(image.height * scale))), Image.BILINEAR
    )
    width, height = mask.size
    pixels = mask.load()
    seen = bytearray(width * height)
    regions = []

    for start_y in range(height):
        for start_x in range(width):
            if seen[start_y * width + start_x] or pixels[start_x, start_y] <= VISIBLE:
                continue
            queue = deque([(start_x, start_y)])
            seen[start_y * width + start_x] = 1
            x0 = x1 = start_x
            y0 = y1 = start_y
            area = 0
            while queue:
                x, y = queue.popleft()
                area += 1
                x0, x1 = min(x0, x), max(x1, x)
                y0, y1 = min(y0, y), max(y1, y)
                for nx, ny in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)):
                    if 0 <= nx < width and 0 <= ny < height:
                        index = ny * width + nx
                        if not seen[index] and pixels[nx, ny] > VISIBLE:
                            seen[index] = 1
                            queue.append((nx, ny))
            if area >= 40:
                regions.append((area, x0, y0, x1 + 1, y1 + 1))

    regions.sort(reverse=True)
    regions = regions[:wanted]
    # read the sheet like a page: top row first, then left to right
    band = max(1, height // 6)
    regions.sort(key=lambda r: (r[2] // band, r[1]))
    return [
        (
            round(x0 / scale), round(y0 / scale),
            min(image.width, round(x1 / scale)), min(image.height, round(y1 / scale)),
        )
        for _, x0, y0, x1, y1 in regions
    ]


def cut_sheet(image, wanted):
    boxes = sprite_regions(image, wanted)
    if len(boxes) < wanted:
        cell_w, cell_h = image.width // 2, image.height // 2
        boxes = [
            (col * cell_w, row * cell_h, (col + 1) * cell_w, (row + 1) * cell_h)
            for row in range(2) for col in range(2)
        ][:wanted]
    return [trim(image.crop(box)) for box in boxes]


PROPS = {
    "Game_Name.webp": ("brand_logo", 560),
    "Golden_Coin_asset.webp": ("art_coin", 220),
    "Large_Treasure_Gemstone_asset.webp": ("art_gem", 240),
    "Treasure_Chest_asset.webp": ("art_chest", 420),
    "Fruit_Tree_asset.webp": ("art_tree", 420),
    "Berry_Bush_asset.webp": ("art_bush", 360),
    "Lane_Path_asset.webp": ("art_road", 720),
    "Track_Bridge_Section_asset.webp": ("art_road_bridge", 560),
    "Track_Crystal_Section_asset.webp": ("art_road_crystal", 560),
    "Track_Golden_Gate_asset.webp": ("art_gate", 520),
    "Wooden_Bridge_asset.webp": ("art_bridge", 520),
    "Treasure_Flow_Golden_Stream_asset.webp": ("art_flow_head", 360),
    "Treasure_Flow_Golden_Stream_2_asset.webp": ("art_flow_tail", 400),
    "R_Flow_Golden_Trail_asset.webp": ("art_rmark", 420),
    "Collision_Protection_asset.webp": ("art_shield", 260),
    "Obstacle_Fallen_Log_asset.webp": ("art_log", 340),
    "Obstacle_Fruit_Crate_asset.webp": ("art_crate", 340),
    "Obstacle_Mushroom_Cluster_asset.webp": ("art_mushrooms", 320),
    "Obstacle_Rock_Pile_asset.webp": ("art_rocks", 320),
    "Obstacle_Thorn_Vine_asset.webp": ("art_thorns", 340),
}

SETS = {
    "Fruit_Set_01_asset.webp": (["art_fruit_a", "art_fruit_b", "art_fruit_c", "art_fruit_d"], 230),
    "Fruit_Set_02_asset.webp": (["art_fruit_e", "art_fruit_f", "art_fruit_g", "art_fruit_h"], 230),
    "Berry_Set_01_asset.webp": (["art_berry_a", "art_berry_b", "art_berry_c", "art_berry_d"], 210),
    "Berry_Set_02_asset.webp": (["art_berry_e", "art_berry_f", "art_berry_g", "art_berry_h"], 210),
    "Golden_Bell_Set_01_asset.webp": (["art_bell_1", "art_bell_2", "art_bell_3", "art_bell_4"], 260),
    "Golden_Bell_Set_02_asset.webp": (["art_bell_5", "art_bell_6", "art_bell_7"], 260),
    "Obstacle_Set_01_asset.webp": (["art_boulder", "art_stump", "art_box", "art_roots"], 320),
    "Obstacle_Set_02_asset.webp": (["art_vine", "art_hedge", "art_branch", "art_barrel"], 320),
    "Decorative_Plants_Set_asset.webp": (["art_plant_1", "art_plant_2", "art_plant_3", "art_plant_4"], 300),
    "Decorative_Stones_Set_asset.webp": (["art_stone_1", "art_stone_2", "art_stone_3", "art_stone_4"], 300),
}

SCENES = {
    "Fruit_Valley_Background_asset.webp": "scene_valley",
    "Berry_Grove_Background_asset.webp": "scene_grove",
    "Golden_Orchard_Background_asset.webp": "scene_orchard",
    "Crystal_Garden_Background_asset.webp": "scene_crystal",
    "Royal_Treasure_Valley_Background_asset.webp": "scene_royal",
}

CLIPS = {
    "Fruit_Collect_asset.mp3": "snd_fruit",
    "Berry_Collect_asset.mp3": "snd_berry",
    "Golden_Bell_Activation_asset.mp3": "snd_bell",
    "Golden_Bell_Sequence_asset.mp3": "snd_bells",
    "R_Flow_Activation_asset.mp3": "snd_rflow",
    "Flow_Streak_asset.mp3": "snd_streak",
    "Streak_Break_asset.mp3": "snd_break",
    "Obstacle_Collision_asset.mp3": "snd_hit",
    "Treasure_Chest_Open_asset.mp3": "snd_chest",
    "Major_Reward_asset.mp3": "snd_reward",
    "New_Area_Unlock_asset.mp3": "snd_unlock",
    "Defeat_asset.mp3": "snd_defeat",
    "Button_Click_asset.mp3": "snd_tap",
    "Menu_Open_asset.mp3": "snd_open",
    "Menu_Close_asset.mp3": "snd_close",
}


def launcher_icons():
    """Adaptive icon that shows the whole artwork and still fills the mask.

    An adaptive layer is 108dp wide but only the middle 72dp survives masking.
    The artwork is therefore drawn at 66dp on the foreground, where every mask
    shape keeps it complete, while the background repeats the same picture
    zoomed and blurred so no mask can ever expose an empty edge.
    """
    source = Image.open(os.path.join(RAW_ART, "Icon.png")).convert("RGBA")
    side = min(source.size)
    square = source.crop((
        (source.width - side) // 2,
        (source.height - side) // 2,
        (source.width - side) // 2 + side,
        (source.height - side) // 2 + side,
    )).resize((432, 432), Image.LANCZOS)

    flat = Image.new("RGB", square.size, (18, 48, 33))
    flat.paste(square, mask=square.split()[3])

    # legacy launchers apply no mask, so they get the artwork edge to edge
    flat.save(os.path.join(LAUNCHER, "ic_launcher.webp"), "WEBP", quality=95, method=6)
    flat.save(os.path.join(LAUNCHER, "ic_launcher_round.webp"), "WEBP", quality=95, method=6)

    backdrop = flat.resize((596, 596), Image.LANCZOS).crop((82, 82, 514, 514))
    backdrop = backdrop.filter(ImageFilter.GaussianBlur(16))
    backdrop = ImageEnhance.Brightness(backdrop).enhance(0.72)
    backdrop.save(os.path.join(LAUNCHER, "ic_launcher_background.webp"), "WEBP", quality=92, method=6)

    inner = 264  # 66dp of the 108dp layer: inside the guaranteed safe zone
    layer = Image.new("RGBA", (432, 432), (0, 0, 0, 0))
    art = square.resize((inner, inner), Image.LANCZOS)
    offset = (432 - inner) // 2
    layer.paste(art, (offset, offset), art)
    layer.save(os.path.join(LAUNCHER, "ic_launcher_foreground.webp"), "WEBP", quality=95, method=6)
    print("   launcher icon (whole artwork inside the safe zone)")


def run():
    make_folders()

    print("props")
    for file_name, (name, limit) in PROPS.items():
        store(trim(open_art(file_name)), name, limit)

    print("sets")
    for file_name, (names, limit) in SETS.items():
        for sprite, name in zip(cut_sheet(open_art(file_name), len(names)), names):
            store(sprite, name, limit)

    print("scenes")
    for file_name, name in SCENES.items():
        store(open_art(file_name), name, 1440, quality=84, flatten=True)

    print("boot screens")
    store(open_art("Vertical_Loading_Screen.webp"), "boot_portrait", 1600, quality=86, flatten=True)
    store(open_art("Horizontal_Loading_Screen.webp"), "boot_landscape", 1600, quality=86, flatten=True)

    print("clips")
    for file_name, name in CLIPS.items():
        shutil.copyfile(os.path.join(RAW_ART, file_name), os.path.join(SOUNDS, name + ".mp3"))
        print("   %s" % name)

    print("launcher")
    launcher_icons()


if __name__ == "__main__":
    import sys

    if len(sys.argv) > 1 and sys.argv[1] == "icons":
        make_folders()
        launcher_icons()
    else:
        run()
