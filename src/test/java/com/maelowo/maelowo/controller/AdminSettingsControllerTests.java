package com.maelowo.maelowo.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest(properties = {
        "maelowo.admin.username=test-admin",
        "maelowo.admin.password=local-test-password-123"
})
@AutoConfigureMockMvc
class AdminSettingsControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void requiresAdminAuthenticationForSettings() throws Exception {
        mockMvc.perform(get("/admin/settings"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void rendersTheSettingsPageWithStoreInformation() throws Exception {
        mockMvc.perform(get("/admin/settings"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/settings"))
                .andExpect(content().string(containsString("Admin Settings")))
                .andExpect(content().string(containsString("011 237 0008")))
                .andExpect(content().string(containsString("Kisumu, Kenya")))
                .andExpect(content().string(containsString("Administrator account settings will be managed here.")));
    }
}
