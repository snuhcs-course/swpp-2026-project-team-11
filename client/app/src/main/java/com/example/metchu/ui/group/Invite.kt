package com.example.metchu.ui.group

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.metchu.BuildConfig
import com.kakao.sdk.share.ShareClient
import com.kakao.sdk.template.model.Link
import com.kakao.sdk.template.model.TextTemplate

/**
 * Sends [text], the invite to room [code]. With a Kakao key in the build and KakaoTalk on the phone it
 * is a KakaoTalk message whose [button] opens this app on the join screen with the code ([inviteCode]);
 * otherwise, or if KakaoTalk refuses, Android's share sheet sends the text alone.
 */
fun shareInvite(context: Context, code: String, text: String, button: String) {
    val share = { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)) }
    if (BuildConfig.KAKAO_NATIVE_APP_KEY.isBlank() || !ShareClient.instance.isKakaoTalkSharingAvailable(context)) return share()
    val template = TextTemplate(text, Link(androidExecutionParams = mapOf(CODE_PARAM to code)), buttonTitle = button)
    ShareClient.instance.shareDefault(context, template) { result, error ->
        if (result != null) {
            context.startActivity(result.intent)
        } else {
            Log.w("Invite", "KakaoTalk would not share the invite", error)
            share()
        }
    }
}

/** The room code of an invite's KakaoTalk button (`kakao<key>://kakaolink?code=<code>`), or null for any other link. */
fun inviteCode(link: String?): String? =
    link?.let { Regex("kakao\\w+://kakaolink\\?(?:.*&)?$CODE_PARAM=(\\d{$CODE_LENGTH})(?:&.*)?").matchEntire(it) }?.groupValues?.get(1)

private const val CODE_PARAM = "code"
