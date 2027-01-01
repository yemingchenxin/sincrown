"""Drifting amber clouds behind the golden balance."""
from math import tau
import random

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

from .common import ASSETS, PREVIEWS, save_png, write_json

ENV = ASSETS / "textures/environment"
C, PIVOT, ARM, SLOPE = 1024, 774, 600, .155
FOCAL, RISE = 960, 528
FOG = (48, 32, 42)
INK, DEEP, OXIDE, COPPER = "#100c18", "#301825", "#68311e", "#b45b21"
AMBER, GOLD, PEARL = "#f19f37", "#ffda79", "#fff3bd"


def clouds(w, h, seed):
    """Wrapped bicubic noise, from continental shelves down to eroded edges."""
    rng = np.random.default_rng(seed)
    field = np.zeros((h, w), np.float32)
    for n in (4, 8, 16, 32, 64, 128, 256, 512):
        tile = np.pad(rng.standard_normal((n, 2*n), dtype=np.float32), 2, mode="wrap")
        layer = Image.fromarray(tile).resize((w, h), Image.Resampling.BICUBIC, box=(2, 2, 2*n+2, n+2))
        field += np.asarray(layer)*(4/n)**.62
    return field


def vault():
    w, h = 2048, 1024
    a = np.linspace(0, tau, w, dtype=np.float32)[None, :]
    v = np.arange(h, dtype=np.float32)[:, None]/h
    smoke = clouds(w, h, 723)
    curl = clouds(w, h, 391)
    field = np.empty((h, w, 3), np.float32)
    field[:] = (13, 10, 25)
    belt = v-.34 + .046*np.sin(3*a+.4*curl) + .018*smoke
    field += np.exp(-(belt/.19)**2)[..., None]*(34, 13, 19)
    field += np.exp(-((belt-.025)/.085)**2)[..., None]*(52, 21, 4)
    rim = np.exp(-((belt+.03)/.038)**2)*np.clip(1+.62*curl, 0, 2.3)
    field += rim[..., None]*(46, 26, 9)
    field += np.exp(-((v-.63+.041*smoke)/.075)**2)[..., None]*(31, 11, 20)
    # Backlit ridges in front of a low furnace, not an evenly lit star field.
    soot = np.clip(1.6*smoke+.67*curl+.7, 0, 1)*np.exp(-((belt-.056)/.13)**2)
    field *= 1-.63*soot[..., None]
    rng = random.Random(894)
    dust = Image.new("RGB", (w, h))
    d = ImageDraw.Draw(dust)
    for i in range(5400):
        x, y = rng.randrange(6, w-6), rng.randrange(28, 836)
        tint = rng.choice((OXIDE, COPPER, "#563447", "#975342", AMBER))
        if i % 24 == 0:
            d.line((x, y-rng.randrange(5, 44), x, y), "#462319")
            d.line((x, y-3, x, y), COPPER)
        if i % 89 == 0:
            d.line((x, y-4, x, y+4), AMBER)
            d.line((x-2, y, x+2, y), AMBER)
            tint = PEARL
        d.point((x, y), tint)
    for r in (2, 9):
        field += np.asarray(dust.filter(ImageFilter.GaussianBlur(r)))*.78
    field += np.asarray(dust)
    haze = np.exp(-((v-.5)/.062)**2)[..., None]
    field *= 1-haze
    field += haze*FOG
    poles = np.clip(np.minimum(v, 1-v-1/h)/.07, 0, 1)[..., None]
    field = field*poles+(1-poles)*(13, 10, 25)
    field[:, -1] = field[:, 0]
    return Image.fromarray(np.clip(field, 0, 255).astype("uint8"))


def sky():
    path = ENV/'treasury_sky.png'
    save_png(vault(),path)
    write_json(path.with_suffix('.png.mcmeta'), {'texture': {'blur':True,'clamp':False}})
