package com.zeroday.aozhe;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** exp_segments.json 的读写。允许顶层为对象（含 EXP_FIXED/segments）或直接为段数组。 */
public final class ExpCurveConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	private ExpCurveConfig() {
	}

	public static ExpCurve defaultCurve(AozheConfig cfg) {
		AozheConfig.ExpCurveCfg c = cfg.expCurve;
		return ExpCurveGenerator.defaultCurve(c.widthStep, c.exponentStep, c.exponentCap, c.maxLevel, c.expFixed);
	}

	public static synchronized ExpCurve loadOrCreate(Path file, AozheConfig cfg) {
		ExpCurve fallback = defaultCurve(cfg);
		try {
			if (Files.notExists(file)) {
				writeDefault(file, fallback);
				AozheMod.LOGGER.info("Created default exp curve: {} ({} segments)", file, fallback.segments().size());
				return fallback;
			}
			String text = Files.readString(file, StandardCharsets.UTF_8);
			JsonElement root = JsonParser.parseString(text);
			double expFixed = cfg.expCurve.expFixed;
			JsonArray array;
			if (root.isJsonArray()) {
				array = root.getAsJsonArray();
			} else if (root.isJsonObject()) {
				JsonObject obj = root.getAsJsonObject();
				if (obj.has("EXP_FIXED") && obj.get("EXP_FIXED").isJsonPrimitive()) {
					try {
						expFixed = obj.get("EXP_FIXED").getAsDouble();
					} catch (RuntimeException ignored) {
						AozheMod.LOGGER.warn("Invalid EXP_FIXED in {}, using config default {}", file, expFixed);
					}
				}
				array = obj.getAsJsonArray("segments");
			} else {
				AozheMod.LOGGER.warn("Unsupported exp curve root in {}, using built-in defaults", file);
				return fallback;
			}
			if (array == null) {
				AozheMod.LOGGER.warn("Missing segments in {}, using built-in defaults", file);
				return fallback;
			}
			List<ExpCurve.Segment> segments = new ArrayList<>();
			for (JsonElement element : array) {
				if (!element.isJsonObject()) {
					continue;
				}
				JsonObject obj = element.getAsJsonObject();
				try {
					int min = obj.get("minLevel").getAsInt();
					int max = obj.get("maxLevel").getAsInt();
					double exponent = obj.get("exponent").getAsDouble();
					if (min >= 1 && max >= min && exponent > 0.0 && Double.isFinite(exponent)) {
						segments.add(new ExpCurve.Segment(min, max, exponent));
					} else {
						AozheMod.LOGGER.warn("Skipping invalid exp segment in {}: {}", file, obj);
					}
				} catch (RuntimeException ex) {
					AozheMod.LOGGER.warn("Skipping malformed exp segment in {}: {}", file, obj);
				}
			}
			if (segments.isEmpty()) {
				AozheMod.LOGGER.warn("No valid segments in {}, using built-in defaults", file);
				return fallback;
			}
			return new ExpCurve(segments, expFixed);
		} catch (IOException | RuntimeException ex) {
			AozheMod.LOGGER.error("Failed to read {}, using built-in exp curve: {}", file, ex.toString());
			return fallback;
		}
	}

	private static void writeDefault(Path file, ExpCurve curve) throws IOException {
		if (file.getParent() != null) {
			Files.createDirectories(file.getParent());
		}
		JsonObject root = new JsonObject();
		root.addProperty("EXP_FIXED", curve.expFixed());
		root.addProperty("fixedFromLevel", curve.fixedFromLevel());
		JsonArray segments = new JsonArray();
		for (ExpCurve.Segment segment : curve.segments()) {
			JsonObject obj = new JsonObject();
			obj.addProperty("minLevel", segment.minLevel());
			obj.addProperty("maxLevel", segment.maxLevel());
			obj.addProperty("exponent", segment.exponent());
			segments.add(obj);
		}
		root.add("segments", segments);
		Files.writeString(file, GSON.toJson(root) + "\n", StandardCharsets.UTF_8);
	}
}
