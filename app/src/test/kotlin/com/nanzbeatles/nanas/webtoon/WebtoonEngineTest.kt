/**
 * NanzBeatles Project (C) 2026
 */

package com.nanzbeatles.nanas.webtoon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebtoonEngineTest {

    @Test
    fun imageAndWebUrls_normalizeCleanly() {
        assertEquals(
            "https://webtoon-phinf.pstatic.net/20261209_204/poster.jpg?type=q70",
            WebtoonParser.normalizeImageUrl("/20261209_204/poster.jpg"),
        )
        assertEquals(
            "https://webtoon-phinf.pstatic.net/20261209_204/panel.png",
            WebtoonParser.normalizeImageUrl("http://webtoon-phinf.pstatic.net/20261209_204/panel.png", qualityParam = null),
        )
        assertEquals(
            "https://m.webtoons.com/id/action/lookism/list?title_no=532",
            WebtoonParser.normalizeWebUrl("/id/action/lookism/list?title_no=532"),
        )
        assertEquals(
            "https://m.webtoons.com/id/canvas/after-the-green-oath/list?title_no=953252",
            WebtoonParser.buildTitleUrl(953252L, WebtoonType.CANVAS, "canvas", "after-the-green-oath"),
        )
    }

    @Test
    fun parseRankingTitles_extractsRankDeltaAndType() {
        val sampleJson = """
            {
              "titleList": [
                {
                  "titleNo": 8077,
                  "title": "44th Period Survival Class",
                  "webtoonType": "WEBTOON",
                  "representGenre": "HORROR",
                  "posterThumbnail": "/20261207_85/thumb.jpg",
                  "likeitCount": 207153,
                  "titleGroupName": "44th-period-survival-class",
                  "rankInfo": {"currentRank": 1, "beforeRank": 8, "changeAmount": 7, "status": "UP"},
                  "titleBadges": ["NEW_EPISODE"],
                  "representGenreSeoCode": "horror",
                  "representGenreMessage": "Horor"
                }
              ]
            }
        """.trimIndent()

        val items = WebtoonParser.parseRankingTitles(sampleJson)
        assertEquals(1, items.size)
        val first = items.first()
        assertEquals(8077L, first.titleNo)
        assertEquals("44th Period Survival Class", first.title)
        assertEquals(WebtoonType.ORIGINALS, first.type)
        assertEquals(1, first.rankInfo?.currentRank)
        assertEquals(7, first.rankInfo?.changeAmount)
        assertTrue(first.isUp)
        assertEquals("https://webtoon-phinf.pstatic.net/20261207_85/thumb.jpg?type=q70", first.thumbnailUrl)
    }

    @Test
    fun parseOriginalsTitleDetail_extractsEmbeddedDtoAndAuthors() {
        val sampleHtml = """
            <html><head></head><body>
            <script>
            window.__titleHomeState__ = {
                imageDomain: 'https://webtoon-phinf.pstatic.net',
                dto: {
                    "point": {"pointMessage": "#2 di Aksi"},
                    "title": {
                        "titleNo": 532,
                        "title": "LOOKISM",
                        "titleGroupName": "lookism",
                        "titleStatusString": "Episode Baru Setiap Jumat",
                        "representGenre": {"seoCode": "action", "code": "ACTION", "displayName": "Aksi"},
                        "posterThumbnail": "/poster.jpg",
                        "synopsis": "Cowok ini punya 2 wujud!",
                        "readCount": 1227656499,
                        "favoriteCount": 4527269
                    },
                    "tag": {"tagList": ["Aksi", "Pertarungan"]},
                    "episodeMeta": {
                        "totalEpisodeCount": 630,
                        "firstEpisodeNo": 1,
                        "lastEpisodeNo": 630,
                        "firstEpisodeViewerMobileWebUrl": "https://m.webtoons.com/id/action/lookism/ep01/viewer?title_no=532&episode_no=1"
                    },
                    "authors": [{"name": "Taejoon Park", "authorType": "CREATED_BY", "otherTitleList": []}],
                    "relatedTitles": []
                }
            };
            </script>
            </body></html>
        """.trimIndent()

        val detail = WebtoonParser.parseTitleDetailHtml(
            html = sampleHtml,
            fallbackTitleNo = 532L,
            fallbackType = WebtoonType.ORIGINALS,
            fallbackUrl = "https://m.webtoons.com/id/a/b/list?title_no=532",
        )
        assertNotNull(detail)
        assertEquals("LOOKISM", detail!!.title)
        assertEquals(630, detail.totalEpisodeCount)
        assertEquals(630, detail.lastEpisodeNo)
        assertEquals("#2 di Aksi", detail.pointBadge)
        assertEquals(listOf("Aksi", "Pertarungan"), detail.tags)
        assertEquals("Taejoon Park", detail.authors.first().name)
    }

    @Test
    fun parseViewerImageListAndLinks_extractsUnquotedJsObjectsAndPrevNext() {
        val viewerHtml = """
            <html><body>
            <h1 class="subj_episode">Ep.02</h1>
            <a href="https://m.webtoons.com/id/action/lookism/ep01/viewer?title_no=532&episode_no=1" class="pg_prev _prevEpisode">Prev</a>
            <a href="https://m.webtoons.com/id/action/lookism/ep03/viewer?title_no=532&episode_no=3" class="pg_next _nextEpisode">Next</a>
            <script type="text/javascript">
            var imageList = [
                {
                    url: "https://webtoon-phinf.pstatic.net/p1.png"
                    , spec: "PNG"
                    , width: 800
                    , height: 1000
                    , backgroundColor: "#FFFFFF"
                    , sortOrder: 0
                },
                {
                    url: "https://webtoon-phinf.pstatic.net/p2.jpg"
                    , spec: "JPG"
                    , width: 700
                    , height: 1400
                    , backgroundColor: "#000000"
                    , sortOrder: 1
                }
            ];
            window.__viewerState__ = {
                scrollViewerParam: { titleNo: 532, titleName: "LOOKISM", genreName: "Aksi", episodeNo: 2 },
                webtoonType: 'webtoon'
            };
            </script>
            </body></html>
        """.trimIndent()

        val data = WebtoonParser.parseEpisodeViewerHtml(viewerHtml, fallbackTitleNo = 532L, fallbackEpisodeNo = 2)
        assertEquals(2, data.images.size)
        assertEquals("https://webtoon-phinf.pstatic.net/p1.png", data.images[0].url)
        assertEquals(0.8f, data.images[0].aspectRatio, 0.01f)
        assertEquals(0.5f, data.images[1].aspectRatio, 0.01f)
        assertEquals("#000000", data.images[1].backgroundColor)
        assertEquals(1, data.prevEpisodeNo)
        assertEquals(3, data.nextEpisodeNo)
        assertEquals("LOOKISM", data.titleName)
        assertEquals("Ep.02", data.episodeTitle)
    }

    @Test
    fun parseSearchAndEpisodes_parsesBucketsAndCursor() {
        val searchJson = """
            {
              "result": {
                "webtoonResult": {"totalCount": 1, "titleList": [{"titleNo": 532, "title": "LOOKISM", "representGenre": "ACTION", "readCount": 1000}]},
                "challengeResult": {"totalCount": 1, "titleList": [{"titleNo": 999, "title": "Indie Karya", "representGenre": "COMEDY", "readCount": 500}]}
              },
              "success": true
            }
        """.trimIndent()
        val sRes = WebtoonParser.parseSearchResult("lookism", searchJson)
        assertEquals(1, sRes.originals.size)
        assertEquals(1, sRes.canvas.size)
        assertEquals(WebtoonType.CANVAS, sRes.canvas.first().type)

        val epJson = """
            {
              "result": {
                "episodeList": [
                  {"episodeNo": 10, "thumbnail": "/ep10.jpg", "episodeTitle": "Ep.10", "viewerLink": "/id/action/lookism/ep10/viewer?title_no=532&episode_no=10", "exposureDateMillis": 1700000000000, "displayUp": true, "hasBgm": true}
                ],
                "nextCursor": 11
              },
              "success": true
            }
        """.trimIndent()
        val page = WebtoonParser.parseEpisodesResponse(epJson)
        assertTrue(page.hasMore)
        assertEquals(11, page.nextCursor)
        assertEquals(10, page.episodes.first().episodeNo)
        assertTrue(page.episodes.first().isNew)
        assertTrue(page.episodes.first().hasBgm)
        assertFalse(WebtoonParser.formatCompactCount(1250000L).isBlank())
    }
}
