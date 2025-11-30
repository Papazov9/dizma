package com.dizma.matcher.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TerminalToStoreMapperTest {

    @Test
    void shouldExtractTerminalIdAndGetStore() {
        // Sample descriptions from real transactions
        assertEquals("Център за матраци", 
                TerminalToStoreMapper.getStoreFromDescription("КТ Пл.чужди BG VS Electr-н.POS T 93993842 #TID# - Плащане ПОС-в мрежата на БОРИКА"));
        
        assertEquals("Магазин Тракия", 
                TerminalToStoreMapper.getStoreFromDescription("КТ Пл.чужди BG VS Electr-н.POS T 93944402 #TID# - Плащане от клиент"));
        
        assertEquals("Дизма Комфорт 6 км", 
                TerminalToStoreMapper.getStoreFromDescription("КТ Пл.чужди BG VS BORICA Electr-н.POS T 93932250 #TID# - Плащане ПОС-в мрежата"));
        
        assertEquals("Онлайн Дизма Комфорт", 
                TerminalToStoreMapper.getStoreFromDescription("КТ Пл.чужди BG VS Electr-н. V5200031 - Плащане чрез виртуален ПОС"));
    }
    
    @Test
    void shouldReturnUnknownForInvalidTerminals() {
        // Invalid terminal IDs
        assertEquals("UNKNOWN", TerminalToStoreMapper.getStoreFromDescription("No terminal ID here"));
        assertEquals("UNKNOWN", TerminalToStoreMapper.getStoreFromDescription("12345678 is not a valid terminal ID"));
        assertEquals("UNKNOWN", TerminalToStoreMapper.getStoreFromDescription(null));
        assertEquals("UNKNOWN", TerminalToStoreMapper.getStoreFromDescription(""));
    }
    
    @Test
    void shouldExtractTerminalIdFromTidNotation() {
        // Test the #TID# notation
        assertEquals("Чайка", 
                TerminalToStoreMapper.getStoreFromDescription("Payment #TID# 93904035 - Transaction"));
    }
} 