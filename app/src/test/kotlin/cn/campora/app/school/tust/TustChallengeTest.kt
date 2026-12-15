package cn.campora.app.school.tust

import cn.campora.app.*

import org.junit.Assert.*
import org.junit.Test

class TustChallengeTest {
    @Test fun hiddenSms() {
        assertEquals(TustMethod.SMS,parseTustChallenge("<input name='reAuthType' value='3'>","1234")?.method)
    }
    @Test fun javascriptWechatAndAccount() {
        val html="""<script>var reAuthParams={reAuthType:'4',reAuthUserId:'test1234',reAuthTypeName:'wechat'};</script>"""
        val challenge=parseTustChallenge(html,"1234")
        assertEquals(TustMethod.WECHAT,challenge?.method)
        assertEquals("test1234",challenge?.userId)
    }
    @Test fun otpNoSend() {
        val challenge=parseTustChallenge("<script>var reAuthParams={reAuthType:10};</script>","1234")
        assertEquals(TustMethod.OTP,challenge?.method)
        assertNull(challenge?.method?.channel)
        assertTrue(TustMethod.OTP.validCode("123456"))
        assertFalse(TustMethod.OTP.validCode("1234"))
    }
    @Test fun unknownOrConflictingDoesNotGuess() {
        assertNull(parseTustChallenge("<script>var reAuthTypeName='3';</script>","1234"))
        assertNull(parseTustChallenge("<input name='reAuthType' value='99'>","1234"))
        assertNull(parseTustChallenge("<input name='reAuthType' value='3'><script>var reAuthType='4';</script>","1234"))
    }
}
