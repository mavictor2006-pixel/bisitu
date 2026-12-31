package edu.bistu.cs4029.ibistu.ydxg

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.math.BigInteger

class YdxgParserTest {

    @Test
    fun parseCookieInput_handlesCurlHeaderAndBareValue() {
        val curl = """curl 'https://ydxg.bistu.edu.cn/syt/stDmkjHdcylb/queryPage.htm' -H 'Cookie: JSESSIONID=ABC123xg1; path=/'"""
        assertEquals("JSESSIONID=ABC123xg1; path=/", YdxgClient.parseCookieInput(curl))

        val curlB = """curl -b "JSESSIONID=XYZ789xg1" https://ydxg.bistu.edu.cn"""
        assertEquals("JSESSIONID=XYZ789xg1", YdxgClient.parseCookieInput(curlB))

        assertEquals("JSESSIONID=RAW123456xg1", YdxgClient.parseCookieInput("RAW123456xg1"))
        assertEquals("JSESSIONID=KEEP=1; foo=bar", YdxgClient.parseCookieInput("Cookie: JSESSIONID=KEEP=1; foo=bar;"))
    }

    @Test
    fun parseActivitiesJson_extractsExpectedFieldsAndCategory() {
        val json = """
            {
              "totalPage": 1,
              "currentPage": 0,
              "total": 1,
              "data": [
                {
                  "id": "act-101",
                  "hdmc": "人工智能科普讲座",
                  "hdlx": "思想成长",
                  "hdjb": "校级",
                  "hdfl": "创新创业",
                  "status": "报名中",
                  "signupNum": "32",
                  "lqrs": "100",
                  "bmkssj": "2026-12-20 09:00",
                  "bmjssj": "2026-12-22 18:00",
                  "hdkssj": "2026-12-23 14:00",
                  "hdjssj": "2026-12-23 16:00",
                  "address": "沙河校区教三101",
                  "xfsl": "0.5",
                  "lqfs": "先到先得"
                }
              ]
            }
        """.trimIndent()

        val list = YdxgClient.parseActivitiesJson(json)
        assertEquals(1, list.size)
        val act = list.first()
        assertEquals("act-101", act.id)
        assertEquals("人工智能科普讲座", act.name)
        assertEquals("创新创业", act.category)
        assertEquals("0.5", act.credits)
        assertEquals("32", act.signupCount)
        assertEquals("100", act.quota)
        assertEquals(
            "https://ydxg.bistu.edu.cn/webApp/xuegong/index.html#/dmkj/detailViews?id=act-101",
            act.detailUrl
        )
    }

    @Test
    fun parseActivitiesJson_prefersRealNameAndNumericXfWithoutNullLeak() {
        val json = """
            {
              "total": 1,
              "data": [
                {
                  "id": "53d2edc6a279aaa601a297c4185e0b23",
                  "dwmc": "信息与通信工程学院",
                  "hdmc": "院级三等奖",
                  "name": "2026年度信通学院颁奖典礼暨元旦晚会",
                  "xf": 2,
                  "xfdw": "学分",
                  "hdjb": "院级",
                  "hdfl": "思想引领类相关赛事荣誉",
                  "hdlx": "思想成长与品德修养",
                  "address": null
                }
              ]
            }
        """.trimIndent()

        val list = YdxgClient.parseActivitiesJson(json)
        assertEquals(1, list.size)
        val act = list.first()
        assertEquals("2026年度信通学院颁奖典礼暨元旦晚会", act.name)
        assertEquals("院级三等奖", act.subtitle)
        assertEquals("信息与通信工程学院", act.organizer)
        assertEquals("2", act.credits)
        assertEquals("", act.address)
    }

    @Test
    fun parseCategorySummariesJson_handlesRawArrayAndWrappedObject() {
        val rawArray = """
            [{"id":"1","category":"思想成长","xfTotal":"2.5","fz":"2"}]
        """.trimIndent()
        val parsedArray = YdxgClient.parseCategorySummariesJson(rawArray)
        assertEquals(1, parsedArray.size)
        assertEquals("1", parsedArray.first().id)
        assertEquals("思想成长", parsedArray.first().category)
        assertEquals("2.5", parsedArray.first().earnedCredits)
        assertEquals("2", parsedArray.first().targetCredits)

        val wrapped = """
            {"data":[{"id":"2","category":"志愿公益","xfTotal":"1.0","fz":"3"}]}
        """.trimIndent()
        val parsedWrapped = YdxgClient.parseCategorySummariesJson(wrapped)
        assertEquals(1, parsedWrapped.size)
        assertEquals("2", parsedWrapped.first().id)
        assertEquals("志愿公益", parsedWrapped.first().category)
        assertEquals("1.0", parsedWrapped.first().earnedCredits)
        assertEquals("3", parsedWrapped.first().targetCredits)
    }

    @Test
    fun parseSecondClassJson_extractsSummariesAndCredits() {
        val summaryJson = """
            {
              "data": [
                { "PDNF": "2026-2027-1", "DF": "4.5", "XM": "张三", "XH": "2026010001" }
              ]
            }
        """.trimIndent()
        val summaries = YdxgClient.parseTermSummariesJson(summaryJson, "xnxq")
        assertEquals(1, summaries.size)
        assertEquals("2026-2027-1", summaries.first().period)
        assertEquals("4.5", summaries.first().score)

        val groupJson = """
            {"total":1,"data":[{"XH":"2026010691","DWMC":"自动化学院","BJMC":"智能2602","XM":"马珩胜","XFSL":32}]}
        """.trimIndent()
        val groupSummaries = YdxgClient.parseCertifiedGroupSummaryJson(groupJson)
        assertEquals(1, groupSummaries.size)
        assertEquals("32", groupSummaries.first().score)
        assertEquals("马珩胜", groupSummaries.first().studentName)
        assertEquals("已认定总学分 · 智能2602", groupSummaries.first().period)

        val creditJson = """
            {
              "data": [
                {
                  "id": "c-1",
                  "hdmc": "校园志愿服务",
                  "xmmc": "公益志愿",
                  "xmlb": "志愿公益",
                  "hdjb": "院级",
                  "xfsl": "1.0",
                  "status": "已通过",
                  "hjqk": "优秀志愿者",
                  "createTime": "2026-12-10"
                }
              ]
            }
        """.trimIndent()
        val credits = YdxgClient.parseCreditItemsJson(creditJson)
        assertEquals(1, credits.size)
        assertEquals("校园志愿服务", credits.first().activityName)
        assertEquals("1.0", credits.first().credits)
        assertEquals("优秀志愿者", credits.first().award)
    }

    @Test
    fun secJsAndOhdaveRsaEncryption_roundTripsLittleEndianTicket() {
        val secJs = """
            function _DK(){return "\x61\x62\x63\x31\x32\x33";}
            function _M(){return "\x30\x30\x61\x63\x30\x39";}
            function _E(){return "\x30\x31\x30\x30\x30\x31";}
        """.trimIndent()
        val triple = YdxgClient.parseSecJsParams(secJs)
        assertNotNull(triple)
        assertEquals("abc123", triple!!.first)
        assertEquals("00ac09", triple.second)
        assertEquals("010001", triple.third)

        // Generate a deterministic 256-bit RSA keypair to verify ohdave little-endian modPow
        val p = BigInteger("F7E75FDC469067FFDC4E847C51F452DF", 16)
        val q = BigInteger("E85CED54AF57E53E092113E62F436F4F", 16)
        val n = p.multiply(q)
        val phi = p.subtract(BigInteger.ONE).multiply(q.subtract(BigInteger.ONE))
        val e = BigInteger("010001", 16)
        val d = e.modInverse(phi)

        val dk = "vp2testdk0123456"
        val ticket = "ST-98765-abcdef"
        val cipherHex = YdxgClient.encryptSzxgTicket(dk, ticket, e.toString(16), n.toString(16))

        val recoveredPlain = cipherHex.split(" ").joinToString("") { chunkHex ->
            val m = BigInteger(chunkHex, 16).modPow(d, n)
            // Strip positive sign byte if BigInteger.toByteArray() prepends 0x00
            val rawBytes = m.toByteArray().let { arr ->
                if (arr.size > 1 && arr[0] == 0.toByte()) arr.copyOfRange(1, arr.size) else arr
            }
            String(rawBytes.reversedArray(), Charsets.US_ASCII)
        }
        assertEquals(dk + ticket, recoveredPlain)
    }

    @Test
    fun formatYdxgTime_formatsEpochMillisAndKeepsDateStrings() {
        assertEquals("2026-11-03 16:56", YdxgClient.formatYdxgTime("1793696174273"))
        assertEquals("2026-12-20 14:00", YdxgClient.formatYdxgTime("2026-12-20 14:00"))
        assertEquals("", YdxgClient.formatYdxgTime(""))
    }
}
