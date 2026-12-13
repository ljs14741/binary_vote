package com.example.vote.common;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;

class EditAuthTest {

    @Test
    void 확인표시_없으면_거부() {
        MockHttpSession session = new MockHttpSession();
        assertThrows(ResponseStatusException.class, () -> EditAuth.require(session, EditAuth.voteKey(1L)));
    }

    @Test
    void 확인표시_있으면_그_번호만_통과() {
        MockHttpSession session = new MockHttpSession();
        EditAuth.mark(session, EditAuth.voteKey(1L));
        assertDoesNotThrow(() -> EditAuth.require(session, EditAuth.voteKey(1L)));
        assertThrows(ResponseStatusException.class, () -> EditAuth.require(session, EditAuth.voteKey(2L)));
        assertThrows(ResponseStatusException.class, () -> EditAuth.require(session, EditAuth.meetKey(1L)));
    }

    @Test
    void 유효시간_지나면_거부() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(EditAuth.voteKey(1L), System.currentTimeMillis() - EditAuth.TTL_MILLIS - 1);
        assertFalse(EditAuth.isValid(session, EditAuth.voteKey(1L)));
    }

    @Test
    void 지우면_거부() {
        MockHttpSession session = new MockHttpSession();
        EditAuth.mark(session, EditAuth.meetKey(3L));
        EditAuth.clear(session, EditAuth.meetKey(3L));
        assertFalse(EditAuth.isValid(session, EditAuth.meetKey(3L)));
    }
}
