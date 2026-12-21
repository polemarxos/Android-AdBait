package com.polemarxos.adbait.core

import org.json.JSONArray
import org.json.JSONObject

/**
 * targets.json at the top of the repository: the same ad and tracker lists as the app, for the browser
 * test page (it reads the file from GitHub, so it always follows the app). A unit test keeps it up to date.
 */
object TargetsJson {
    fun build(version: String): String {
        fun list(l: List<Target>) = JSONArray().apply {
            l.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("url", it.url)) }
        }
        val groups = JSONObject()
            .put("AD_NETWORKS", list(Targets.adNetworks))
            .put("TRACKERS", list(Targets.trackers))
            .put("WEB_ADS", list(Targets.web))
            .put("HTTPS_ONLY", list(Targets.httpsOnly))
        val shares = JSONObject().apply { Category.entries.forEach { put(it.name, it.share) } }
        return JSONObject()
            .put("app", "AdBait")
            .put("version", version)
            .put("controls", list(Targets.controls))
            .put("groups", groups)
            .put("shares", shares)
            .toString(2).replace("\\/", "/") + "\n"
    }
}
