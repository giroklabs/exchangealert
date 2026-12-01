package com.greego86.exchangealert

import android.app.Activity
import com.google.android.play.core.review.ReviewManagerFactory

/** 별점 요청: 일을 끝낸 2·5번째에만(iOS ReviewAsk와 같음). 실제로 띄울지는 Google이 정한다. */
object ReviewAsk {
    fun didFinishTask(activity: Activity) {
        val prefs = activity.getSharedPreferences("review", Activity.MODE_PRIVATE)
        val n = prefs.getInt("finished", 0) + 1
        prefs.edit().putInt("finished", n).apply()
        if (n != 2 && n != 5) return
        val manager = ReviewManagerFactory.create(activity)
        manager.requestReviewFlow().addOnSuccessListener { info -> manager.launchReviewFlow(activity, info) }
    }
}
