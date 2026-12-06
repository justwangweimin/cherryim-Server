/*
 * Copyright 2002-2011 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.cherryim.basic.utils;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 临时令牌（Sa-Token temp-token）载荷工具。
 *
 * <p>背景：Sa-Token 把对象写入 Redis 时，序列化器按对象类型分两条路径——
 * Map 走 mapObjectMapper（不写类型信息），其它对象（含 String）走开启了 default typing 的
 * objectMapper。若直接把 JSON 文本当作 String 传给 createToken，落库值会变成
 * <b>外层带引号的 JSON 字符串字面量</b>（形如 {@code "{\"userId\":1}"}），
 * 之后用 Hutool {@code JSONUtil.parseObj} 读取原始串时抛出
 * {@code A JSONObject text must begin with '{'}，
 * 导致刷新令牌流程整体失败、登录态立即失效。
 *
 * <p>本工具统一两件事：
 * <ol>
 *   <li>{@link #buildPayload(JSONObject)} 产出带 {@code @class} 的 Map 载荷，
 *       使 Sa-Token 落库为裸 JSON（以 {@code &#123;} 开头），可被 Sa-Token 与 Hutool 双向解析；</li>
 *   <li>{@link #parse(Object)} 兼容解析历史遗留格式（外层带引号的 JSON），
 *       保证升级期间存量令牌依旧可用。</li>
 * </ol>
 *
 * @author cherryim
 */
public class TempTokenUtils {

	/**
	 * Jackson default typing 的类型属性名。
	 */
	public static final String CLASS_KEY = "@class";

	/**
	 * 载荷类型标识：统一使用 HashMap，便于 Jackson default typing 还原。
	 */
	public static final String CLASS_HASH_MAP = "java.util.HashMap";

	/**
	 * 载荷创建时间（毫秒时间戳）。
	 */
	public static final String CREATE_TIME_KEY = "ct";

	/**
	 * 清理历史令牌时的保留窗口（毫秒）：窗口内新建的令牌不参与清理，
	 * 避免并发刷新时后到的请求删掉先到请求刚生成的令牌。
	 */
	public static final long CLEAN_KEEP_WINDOW_MILLIS = 60_000L;

	private TempTokenUtils() {
	}

	/**
	 * 构造可直接交给 {@code SaTempUtil.createToken} 的载荷。
	 *
	 * <p>传入 Map 而非 JSON 文本，是为了让 Sa-Token 走 mapObjectMapper 分支，
	 * 落库值为以 <code>&#123;</code> 开头的裸 JSON；同时携带 {@code @class}，
	 * 使 Jackson default typing 能把它还原成 Map 供后续读取。
	 *
	 * @param source 业务字段集合，可为空
	 * @return 载荷
	 */
	public static Map<String, Object> buildPayload(JSONObject source) {
		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put(CLASS_KEY, CLASS_HASH_MAP);
		if (source != null) {
			for (String key : source.keySet()) {
				if (CLASS_KEY.equals(key)) {
					continue;
				}
				payload.put(key, source.get(key));
			}
		}
		payload.put(CREATE_TIME_KEY, System.currentTimeMillis());
		return payload;
	}

	/**
	 * 兼容解析临时令牌载荷。
	 *
	 * <p>支持以下形态：
	 * <ul>
	 *   <li>Map / JSONObject（Sa-Token 反序列化后的对象，或新格式落库值）；</li>
	 *   <li>裸 JSON 文本（以 <code>&#123;</code> 开头）；</li>
	 *   <li>历史遗留格式：外层带引号的 JSON 字符串字面量。</li>
	 * </ul>
	 *
	 * @param raw 原始值，可为空
	 * @return 解析结果，解析失败返回 null（不抛异常，避免中断整轮清理）
	 */
	public static JSONObject parse(Object raw) {
		if (raw == null) {
			return null;
		}
		if (raw instanceof JSONObject) {
			return (JSONObject) raw;
		}
		if (raw instanceof Map) {
			try {
				return new JSONObject((Map<String, Object>) raw);
			} catch (Exception e) {
				return null;
			}
		}
		String text = raw.toString().trim();
		if (StrUtil.isEmpty(text)) {
			return null;
		}
		// 裸 JSON
		if (text.charAt(0) == '{') {
			try {
				return JSONUtil.parseObj(text);
			} catch (Exception e) {
				return null;
			}
		}
		// 历史遗留：外层带引号的 JSON 字符串字面量，先剥壳再解析
		if (text.charAt(0) == '"' && text.length() > 1 && text.charAt(text.length() - 1) == '"') {
			try {
				String inner = unescape(text.substring(1, text.length() - 1));
				if (inner.startsWith("{")) {
					return JSONUtil.parseObj(inner);
				}
			} catch (Exception e) {
				return null;
			}
		}
		return null;
	}

	/**
	 * 判断载荷是否处于保留窗口内（即是否为刚刚生成的令牌）。
	 *
	 * <p>没有创建时间戳的历史令牌视为陈旧，可被清理。
	 *
	 * @param payload 载荷
	 * @return true 表示刚刚生成，不应被清理
	 */
	public static boolean isFresh(JSONObject payload) {
		if (payload == null) {
			return false;
		}
		Long createTime = payload.getLong(CREATE_TIME_KEY);
		if (createTime == null) {
			return false;
		}
		return System.currentTimeMillis() - createTime < CLEAN_KEEP_WINDOW_MILLIS;
	}

	/**
	 * JSON 字符串反转义（仅处理引号、反斜杠、换行等常见转义，以及 Unicode 四位转义）。
	 *
	 * @param text 待反转义文本
	 * @return 反转义后的文本
	 */
	private static String unescape(String text) {
		StringBuilder sb = new StringBuilder(text.length());
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (c == '\\' && i + 1 < text.length()) {
				char next = text.charAt(++i);
				switch (next) {
					case '"':
						sb.append('"');
						break;
					case '\\':
						sb.append('\\');
						break;
					case '/':
						sb.append('/');
						break;
					case 'n':
						sb.append('\n');
						break;
					case 't':
						sb.append('\t');
						break;
					case 'r':
						sb.append('\r');
						break;
					case 'b':
						sb.append('\b');
						break;
					case 'f':
						sb.append('\f');
						break;
					case 'u':
						if (i + 4 < text.length()) {
							sb.append((char) Integer.parseInt(text.substring(i + 1, i + 5), 16));
							i += 4;
						}
						break;
					default:
						sb.append(next);
						break;
				}
			} else {
				sb.append(c);
			}
		}
		return sb.toString();
	}

}
