package com.fuckbvv.xposed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryUriRewriterTest {

    @Test
    fun detectsStoryScheme() {
        assertTrue(StoryUriRewriter.isStoryUri("bilibili://story/123456"))
        assertTrue(StoryUriRewriter.isStoryUri("bilibili://story/123456?cid=999&story_mode=1"))
        assertTrue(StoryUriRewriter.isStoryUri("bilibili://story/?aid=123456"))
        assertTrue(StoryUriRewriter.isStoryUri("bilibili://story?aid=123456"))
        assertTrue(StoryUriRewriter.isStoryUri("https://www.bilibili.com/story/123456?foo=bar"))
    }

    @Test
    fun ignoresNonStoryRoutesIncludingHistory() {
        assertFalse(StoryUriRewriter.isStoryUri("bilibili://history"))
        assertFalse(StoryUriRewriter.isStoryUri("bilibili://history/123"))
        assertFalse(StoryUriRewriter.isStoryUri("bilibili://video/123456"))
        assertFalse(StoryUriRewriter.isStoryUri("bilibili://live/12345"))
        assertFalse(StoryUriRewriter.isStoryUri("https://www.bilibili.com/video/BV1xx411c7mD"))
        assertFalse(StoryUriRewriter.isStoryUri(null))
        assertFalse(StoryUriRewriter.isStoryUri(""))
    }

    @Test
    fun rewritesStoryUriToNormalVideoUriAndStripsStoryParams() {
        val result = StoryUriRewriter.rewrite(
            "bilibili://story/11223344?cid=5566&story_mode=1&trackid=abc&is_story=1"
        )
        assertEquals("bilibili://video/11223344?cid=5566&trackid=abc", result)
    }

    @Test
    fun rewritesStoryUriUsingQueryAidWhenPathMissing() {
        val result = StoryUriRewriter.rewrite("bilibili://story/?aid=998877&cid=111")
        assertEquals("bilibili://video/998877?aid=998877&cid=111", result)
    }

    @Test
    fun rewritesWebStoryUrlToNormalVideoUri() {
        val result = StoryUriRewriter.rewrite("https://www.bilibili.com/story/BV1xx411c7mD?p=1")
        assertEquals("bilibili://video/BV1xx411c7mD?p=1", result)
    }

    @Test
    fun returnsNullForNonStoryUri() {
        assertNull(StoryUriRewriter.rewrite("bilibili://video/123456"))
        assertNull(StoryUriRewriter.rewrite("bilibili://history"))
    }
}
