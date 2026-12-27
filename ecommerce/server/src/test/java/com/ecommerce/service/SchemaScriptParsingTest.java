package com.ecommerce.service;

import java.sql.Connection;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SchemaScriptParsingTest {
    @Test void springInitializationKeepsEachTriggerFunctionInOneStatement() throws Exception {
        var connection=mock(Connection.class);
        var statement=mock(Statement.class);
        when(connection.createStatement()).thenReturn(statement);
        when(statement.getUpdateCount()).thenReturn(-1);
        ScriptUtils.executeSqlScript(connection,new ClassPathResource("schema.sql"));
        var executed=ArgumentCaptor.forClass(String.class);
        verify(statement,atLeastOnce()).execute(executed.capture());
        var functions=executed.getAllValues().stream()
            .filter(sql->sql.startsWith("CREATE OR REPLACE FUNCTION notify_catalog_")).toList();
        assertEquals(2,functions.size());
        for(var function:functions) {
            assertTrue(function.contains("END;"),function);
            assertTrue(function.endsWith("' LANGUAGE plpgsql"),function);
        }
        assertTrue(functions.getFirst().contains("RETURN NEW;"));
        assertTrue(functions.getLast().contains("RETURN NULL;"));
        assertFalse(executed.getAllValues().stream().anyMatch(sql->sql.startsWith("PERFORM ") || sql.startsWith("ELSIF ")));
    }
}
