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
            l.forEach { t ->
                val o = JSONObject().put("id", t.id).put("name", t.name).put("url", t.url)
                t.check?.let { o.put("check", it) }
                t.setup?.let { o.put("setup", it) }
                t.img?.let { o.put("img", JSONArray().put(it.first).put(it.second)) }
                put(o)
            }
        }
        val groups = JSONObject()
            .put("AD_NETWORKS", list(Targets.adNetworks))
            .put("TRACKERS", list(Targets.trackers))
            .put("WEB_ADS", list(Targets.web))
            .put("HIDDEN", list(Targets.cloaked + Targets.wildcard))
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
