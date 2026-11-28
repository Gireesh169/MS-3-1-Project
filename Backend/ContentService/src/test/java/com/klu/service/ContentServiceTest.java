package com.klu.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.klu.dto.ContentRequest;
import com.klu.entity.Content;
import com.klu.enums.ContentType;
import com.klu.repository.ContentRepository;

@ExtendWith(MockitoExtension.class)
class ContentServiceTest {

    @Mock
    private ContentRepository repository;

    @InjectMocks
    private ContentService contentService;

    private ContentRequest contentRequest;
    private Content testContent;

    @BeforeEach
    void setUp() {
        contentRequest = new ContentRequest();
        contentRequest.setTitle("Cloud Computing");
        contentRequest.setAuthor("John Doe");
        contentRequest.setDescription("A comprehensive guide");
        contentRequest.setType(ContentType.BOOK);

        testContent = new Content();
        testContent.setId(1L);
        testContent.setTitle("Cloud Computing");
        testContent.setAuthor("John Doe");
        testContent.setDescription("A comprehensive guide");
        testContent.setType(ContentType.BOOK);
        testContent.setFileName("none");
        testContent.setFilePath("none");
    }

    @Test
    void create_ShouldSaveAndReturnContent() {
        when(repository.save(any(Content.class))).thenAnswer(invocation -> {
            Content c = invocation.getArgument(0);
            c.setId(1L);
            return c;
        });

        Content created = contentService.create(contentRequest);

        assertNotNull(created);
        assertEquals("Cloud Computing", created.getTitle());
        assertEquals("John Doe", created.getAuthor());
        assertEquals("A comprehensive guide", created.getDescription());
        assertEquals(ContentType.BOOK, created.getType());
        assertEquals("none", created.getFileName());
        assertEquals("none", created.getFilePath());
        assertNotNull(created.getCreatedAt());

        verify(repository).save(any(Content.class));
    }

    @Test
    void getAll_ShouldReturnListOfContent() {
        when(repository.findAll()).thenReturn(List.of(testContent));

        List<Content> all = contentService.getAll();

        assertNotNull(all);
        assertEquals(1, all.size());
        assertEquals("Cloud Computing", all.get(0).getTitle());
        verify(repository).findAll();
    }

    @Test
    void getById_WhenContentExists_ShouldReturnContent() {
        when(repository.findById(1L)).thenReturn(Optional.of(testContent));

        Content found = contentService.getById(1L);

        assertNotNull(found);
        assertEquals(1L, found.getId());
        assertEquals("Cloud Computing", found.getTitle());
        verify(repository).findById(1L);
    }

    @Test
    void getById_WhenContentNotFound_ShouldReturnNull() {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        Content found = contentService.getById(999L);

        assertNull(found);
        verify(repository).findById(999L);
    }

    @Test
    void delete_WhenContentExists_ShouldDeleteFileAndRecord() throws IOException {
        when(repository.findById(1L)).thenReturn(Optional.of(testContent));

        contentService.delete(1L);

        verify(repository).findById(1L);
        verify(repository).delete(testContent);
    }

    @Test
    void delete_WhenContentDoesNotExist_ShouldNotDeleteRecord() throws IOException {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        contentService.delete(999L);

        verify(repository).findById(999L);
        verify(repository, never()).delete(any());
    }
}
