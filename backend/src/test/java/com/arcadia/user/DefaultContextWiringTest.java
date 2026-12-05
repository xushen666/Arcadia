package com.arcadia.user;

import com.arcadia.infrastructure.storage.FileStorageService;
import com.arcadia.infrastructure.storage.ObjectReferenceMapper;
import com.arcadia.infrastructure.storage.impl.FileStorageServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// AI 辅助生成（S4.1）：无存储测试替身的真实 Spring Boot 上下文装配回归测试，确保 FileStorageService 不被误扫描为 MyBatis Mapper。
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DefaultContextWiringTest {

    @Autowired FileStorageService fileStorageService;
    @Autowired ObjectReferenceMapper objectReferenceMapper;
    @Autowired MockMvc mvc;

    @Test
    void realContextBindsFileStorageServiceImplAndObjectReferenceMapperCleanly() throws Exception {
        assertInstanceOf(FileStorageServiceImpl.class, fileStorageService);
        assertNull(fileStorageService.resolveUrl(null));
        assertEquals(0, objectReferenceMapper.countReferences("non-existent-object-key"));

        // 模拟带 Origin 头的同源代理 POST 注册请求
        String uniqueSuffix = Long.toHexString(System.nanoTime());
        mvc.perform(post("/api/v1/auth/register")
                .header("Host", "127.0.0.1:5173")
                .header("Origin", "http://127.0.0.1:5173")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"wire_" + uniqueSuffix.substring(0, 8)
                    + "\",\"email\":\"wire_" + uniqueSuffix + "@example.com\",\"password\":\"WirePass#123\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.code").value("SUCCESS"));
    }
}
