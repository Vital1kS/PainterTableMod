package me.vital1ks.image;

import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.MapColor.Brightness;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

public final class MapPaletteQuantizer {
	public static final int TILE_SIZE = 128;
	private static final boolean ENABLE_DITHERING = true;

	private static final PaletteEntry[] PALETTE = buildPalette();
	private static final Map<Integer, Integer> CLOSEST_CACHE = new HashMap<>();
	private static final Map<Integer, int[]> RGB_TO_LAB_CACHE = new HashMap<>();

	private MapPaletteQuantizer() {
	}

	public static void renderTile(BufferedImage source, MapItemSavedData mapData, int startX, int startY) {
		if (!ENABLE_DITHERING) {
			for (int y = 0; y < TILE_SIZE; y++) {
				for (int x = 0; x < TILE_SIZE; x++) {
					int argb = source.getRGB(startX + x, startY + y);
					int normalized = normalizeArgbNoTransparency(argb);
					int packedId = findClosestPackedId(normalized);
					mapData.setColor(x, y, toPackedByte(packedId));
				}
			}
			return;
		}

		double[][] errR = new double[TILE_SIZE][TILE_SIZE];
		double[][] errG = new double[TILE_SIZE][TILE_SIZE];
		double[][] errB = new double[TILE_SIZE][TILE_SIZE];

		for (int y = 0; y < TILE_SIZE; y++) {
			for (int x = 0; x < TILE_SIZE; x++) {
				int argb = source.getRGB(startX + x, startY + y);
				int normalized = normalizeArgbNoTransparency(argb);

				int r = clampInt((int) Math.round(((normalized >> 16) & 0xFF) + errR[y][x]), 0, 255);
				int g = clampInt((int) Math.round(((normalized >> 8) & 0xFF) + errG[y][x]), 0, 255);
				int b = clampInt((int) Math.round((normalized & 0xFF) + errB[y][x]), 0, 255);

				int packedId = findClosestPackedId((0xFF << 24) | (r << 16) | (g << 8) | b);
				mapData.setColor(x, y, toPackedByte(packedId));

				PaletteEntry chosen = getEntryByPackedId(packedId);
				int dr = r - chosen.r();
				int dg = g - chosen.g();
				int db = b - chosen.b();

				addError(errR, errG, errB, x + 1, y, dr, dg, db, 7.0 / 16.0);
				addError(errR, errG, errB, x - 1, y + 1, dr, dg, db, 3.0 / 16.0);
				addError(errR, errG, errB, x, y + 1, dr, dg, db, 5.0 / 16.0);
				addError(errR, errG, errB, x + 1, y + 1, dr, dg, db, 1.0 / 16.0);
			}
		}
	}

	private static int findClosestPackedId(int argb) {
		Integer cached = CLOSEST_CACHE.get(argb);
		if (cached != null) {
			return cached;
		}

		int[] lab = RGB_TO_LAB_CACHE.computeIfAbsent(argb, MapPaletteQuantizer::rgbToLabLikeMapartHelper);

		double bestDistance = Double.MAX_VALUE;
		int bestPacked = 0;
		for (PaletteEntry entry : PALETTE) {
			double dist = labDistanceNoSqrt(lab, entry.lab());
			if (dist < bestDistance) {
				bestDistance = dist;
				bestPacked = entry.packedId();
			}
		}

		CLOSEST_CACHE.put(argb, bestPacked);
		return bestPacked;
	}

	private static int normalizeArgbNoTransparency(int argb) {
		int a = (argb >>> 24) & 0xFF;
		int r = (argb >> 16) & 0xFF;
		int g = (argb >> 8) & 0xFF;
		int b = argb & 0xFF;

		// No transparency on maps: alpha-composite over white.
		if (a < 255) {
			r = blendOverWhite(r, a);
			g = blendOverWhite(g, a);
			b = blendOverWhite(b, a);
		}

		return (0xFF << 24) | (r << 16) | (g << 8) | b;
	}

	private static int blendOverWhite(int c, int alpha) {
		int out = (c * alpha + 255 * (255 - alpha) + 127) / 255;
		return clampInt(out, 0, 255);
	}

	private static PaletteEntry[] buildPalette() {
		var entries = new java.util.ArrayList<PaletteEntry>();

		// Keep palette logic close to Mapart-Helper:
		// - 3 brightness levels (LOW, NORMAL, HIGH)
		// - water uses NORMAL only
		// - skip NONE
		for (int colorId = 0; colorId < 64; colorId++) {
			MapColor color = MapColor.byId(colorId);
			if (color == MapColor.NONE) {
				continue;
			}

			if (color == MapColor.WATER) {
				int packed = color.getPackedId(Brightness.NORMAL) & 0xFF;
				int argb = MapColor.getColorFromPackedId(packed);
				entries.add(new PaletteEntry(
					packed,
					rgbToLabLikeMapartHelper(argb),
					(argb >> 16) & 0xFF,
					(argb >> 8) & 0xFF,
					argb & 0xFF
				));
				continue;
			}

			Brightness[] br = {Brightness.LOW, Brightness.NORMAL, Brightness.HIGH};
			for (Brightness brightness : br) {
				int packed = color.getPackedId(brightness) & 0xFF;
				int argb = MapColor.getColorFromPackedId(packed);
				entries.add(new PaletteEntry(
					packed,
					rgbToLabLikeMapartHelper(argb),
					(argb >> 16) & 0xFF,
					(argb >> 8) & 0xFF,
					argb & 0xFF
				));
			}
		}

		return entries.toArray(new PaletteEntry[0]);
	}

	private static int[] rgbToLabLikeMapartHelper(int argb) {
		// Intentionally mirrors Mapart-Helper conversion behavior for closest color matching.
		double r = (argb >> 16) & 0xFF;
		double g = (argb >> 8) & 0xFF;
		double b = argb & 0xFF;

		r = (r > 0.04045) ? Math.pow((r + 0.055) / 1.055, 2.4) : r / 12.92;
		g = (g > 0.04045) ? Math.pow((g + 0.055) / 1.055, 2.4) : g / 12.92;
		b = (b > 0.04045) ? Math.pow((b + 0.055) / 1.055, 2.4) : b / 12.92;

		double[] xyz = new double[3];
		xyz[0] = 0.4360747 * r + 0.3850649 * g + 0.1430804 * b;
		xyz[1] = 0.2225045 * r + 0.7168786 * g + 0.0606169 * b;
		xyz[2] = 0.0139322 * r + 0.0971045 * g + 0.7141733 * b;

		xyz[0] = xyz[0] / 0.96422;
		xyz[2] = xyz[2] / 0.82521;

		double[] f = new double[3];
		for (int i = 0; i < 3; i++) {
			double val = xyz[i];
			if (val > (216.0 / 24389.0)) {
				f[i] = Math.pow(val, 1.0 / 3.0);
			} else {
				f[i] = ((24389.0 / 27.0) * val + 16.0) / 116.0;
			}
		}

		int l = (int) (2.55 * (116 * f[1] - 16));
		int a = 128 + (int) (500 * (f[0] - f[1]));
		int bb = 128 + (int) (200 * (f[1] - f[2]));
		return new int[]{l, a, bb};
	}

	private static double labDistanceNoSqrt(int[] lab1, int[] lab2) {
		int dL = lab2[0] - lab1[0];
		int dA = lab2[1] - lab1[1];
		int dB = lab2[2] - lab1[2];
		return dL * dL + dA * dA + dB * dB;
	}

	private static byte toPackedByte(int packedId) {
		int clamped = clampInt(packedId, 0, 255);
		return (byte) (clamped & 0xFF);
	}

	private static PaletteEntry getEntryByPackedId(int packedId) {
		for (PaletteEntry entry : PALETTE) {
			if (entry.packedId() == packedId) {
				return entry;
			}
		}
		// Should never happen for generated packed IDs.
		return PALETTE[0];
	}

	private static void addError(double[][] errR, double[][] errG, double[][] errB, int x, int y, int dr, int dg, int db, double weight) {
		if (x < 0 || y < 0 || x >= TILE_SIZE || y >= TILE_SIZE) {
			return;
		}
		errR[y][x] += dr * weight;
		errG[y][x] += dg * weight;
		errB[y][x] += db * weight;
	}

	private static int clampInt(int value, int min, int max) {
		if (value < min) return min;
		if (value > max) return max;
		return value;
	}

	private record PaletteEntry(int packedId, int[] lab, int r, int g, int b) {
	}
}
