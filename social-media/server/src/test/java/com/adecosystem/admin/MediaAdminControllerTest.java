package com.adecosystem.admin;

import com.adecosystem.connection.MediaConnectionAccess;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.http.MediaType;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class MediaAdminControllerTest {
    private final JdbcTemplate db = mock(JdbcTemplate.class);
    private final MediaAdminDao dao = mock(MediaAdminDao.class);
    private final MediaConnectionAccess access = new MediaConnectionAccess(db);
    private final MediaAdminController controller = new MediaAdminController(dao, access);

    @Test void everyEndpointRejectsAnonymousAndOrdinaryMembersBeforeAccessingData() {
        for (Principal principal : new Principal[] { null, () -> "reader" }) {
            int expected = principal == null ? 401 : 403;
            List<Runnable> calls = List.of(
                () -> controller.users(principal),
                () -> controller.content(principal),
                () -> controller.comments(principal),
                () -> controller.userStatus(principal, 2, new MediaAdminController.UserStatus(false)),
                () -> controller.contentStatus(principal, 3, new MediaAdminController.Visibility(true)),
                () -> controller.commentStatus(principal, 4, new MediaAdminController.Visibility(true)),
                () -> controller.detail(principal, 3),
                () -> controller.image(principal, 3));
            for (Runnable call : calls) {
                assertEquals(expected, assertThrows(ResponseStatusException.class, call::run).getStatusCode().value());
            }
        }
        verifyNoInteractions(dao);
    }

    @Test void administratorRoutesValidateInputAndReturnConflictForProtectedOrStaleRecords() throws Exception {
        var allowed = mock(MediaConnectionAccess.class);
        var mvc = MockMvcBuilders.standaloneSetup(new MediaAdminController(dao, allowed)).build();
        when(dao.users()).thenReturn(List.of(Map.of("username", "reader")));
        mvc.perform(get("/api/admin/users")).andExpect(status().isOk()).andExpect(jsonPath("$.data[0].username").value("reader"));
        mvc.perform(put("/api/admin/users/2/status").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest());
        verify(dao, never()).setUserEnabled(anyLong(), anyBoolean());
        mvc.perform(put("/api/admin/users/2/status").contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":false}"))
            .andExpect(status().isConflict());
        when(dao.setContentHidden(3, true)).thenReturn(true);
        mvc.perform(put("/api/admin/content/3/status").contentType(MediaType.APPLICATION_JSON).content("{\"hidden\":true}"))
            .andExpect(status().isNoContent());
        mvc.perform(put("/api/admin/comments/4/status").contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest());
        when(dao.detail(3)).thenReturn(null);
        mvc.perform(get("/api/admin/content/3")).andExpect(status().isNotFound());
        when(dao.detail(3)).thenReturn(Map.of("body", "完整正文", "hidden", true));
        mvc.perform(get("/api/admin/content/3")).andExpect(status().isOk()).andExpect(jsonPath("$.data.body").value("完整正文"));
        when(dao.setCommentHidden(4, true)).thenReturn(true, false);
        mvc.perform(put("/api/admin/comments/4/status").contentType(MediaType.APPLICATION_JSON).content("{\"hidden\":true}")).andExpect(status().isNoContent());
        mvc.perform(put("/api/admin/comments/4/status").contentType(MediaType.APPLICATION_JSON).content("{\"hidden\":true}")).andExpect(status().isConflict());
    }
}
