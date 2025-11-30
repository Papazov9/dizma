# Frontend Integration Guide for Enhanced Match Display

## Overview
The new `/api/matches/comprehensive` endpoint provides all the data needed for the customer's 4-section display with highlighting and confidence indicators.

## API Response Structure

```json
{
  "matchId": 1,
  "storeLocation": "Магазин Тракия",
  "confidenceScore": 90.0,
  "confidenceLevel": "HIGH",
  "matchIndicators": {
    "amountMatch": true,
    "clientNameMatch": true,
    "dateProximity": true,
    "invoiceNumberMatch": true,
    "storeLocationMatch": true
  },
  "scenarioInfo": {
    "code": "D1",
    "description": "Direct Sale - Single payment for completed order",
    "category": "DIRECT_SALE",
    "badgeColor": "#28a745"
  },
  "bankSection": {
    "storeName": "Магазин Тракия",
    "transactionDate": "2024-12-30T15:05:43",
    "bankAmount": 2060.00,
    "beneficiary": "ТИ БИ АЙ БАНК ЕАД",
    "paymentReference": "0001201645 4054370675",
    "referenceCode": "001PBIU2436502XZ",
    "description": "Получен кредитен превод БИСЕРА ТИ БИ АЙ БАНК ЕАД 0001201645 4054370675 BG96TBIB93101000000128"
  },
  "invoiceSection": {
    "invoiceNumber": "0001201645",
    "invoiceDate": "2024-12-03",
    "amount": 2060.00,
    "paymentType": "Платежно нареждане",
    "orderNumber": "901729",
    "clientName": "Ти Би Ай Кредит",
    "storeName": "Магазин Тракия",
    "expeditionNote": "Basic expedition note from invoice"
  },
  "orderSection": {
    "documentNumber": "901729",
    "documentDate": "2024-12-03",
    "amount": 2060.00,
    "contractorId": null,
    "contractorName": "Ти Би Ай Кредит",
    "remarks": "Цветелина Атанасова УЛ . \"Димитър Хаджикоцев\" №52-54",
    "warehouseCode": "0038",
    "warehouseName": "Магазин Тракия",
    "scenarioCode": "D1",
    "clientName": "Ти Би Ай Кредит",
    "hasMetadata": true
  },
  "expeditionSection": {
    "documentNumber": "901729",
    "documentDate": "2024-12-03",
    "amount": 2060.00,
    "contractorName": "Ти Би Ай Кредит",
    "expeditionNote": "Цветелина Атанасова УЛ . \"Димитър Хаджикоцев\" №52-54",
    "source": "metadata_orders_20241203.xlsx",
    "warehouseName": "Магазин Тракия",
    "hasMetadata": true
  }
}
```

## Frontend Implementation Examples

### 1. Confidence Score Display

```javascript
function renderConfidenceIndicator(confidenceLevel, confidenceScore) {
  const config = {
    'HIGH': { emoji: '🟢', color: '#28a745', text: 'High Confidence' },
    'MEDIUM': { emoji: '🟡', color: '#ffc107', text: 'Medium Confidence' },
    'LOW': { emoji: '🔴', color: '#dc3545', text: 'Low Confidence' }
  };
  
  const conf = config[confidenceLevel];
  
  return `
    <div class="confidence-indicator" style="color: ${conf.color}">
      <span class="confidence-emoji">${conf.emoji}</span>
      <span class="confidence-text">${conf.text}</span>
      <span class="confidence-score">(${confidenceScore.toFixed(1)}%)</span>
    </div>
  `;
}
```

### 2. Field Highlighting for Exact Matches

```javascript
function renderFieldWithHighlight(value, isMatched, label) {
  const highlightClass = isMatched ? 'field-exact-match' : '';
  const matchIcon = isMatched ? '✓' : '';
  
  return `
    <div class="field-container ${highlightClass}">
      <label>${label}</label>
      <span class="field-value">${value}</span>
      ${matchIcon && `<span class="match-icon">${matchIcon}</span>`}
    </div>
  `;
}

// Usage examples:
function renderBankSection(bankSection, matchIndicators) {
  return `
    <div class="bank-section">
      <h3>БАНКА 🏦</h3>
      ${renderFieldWithHighlight(
        bankSection.bankAmount, 
        matchIndicators.amountMatch, 
        'Банкова сума'
      )}
      ${renderFieldWithHighlight(
        bankSection.transactionDate, 
        matchIndicators.dateProximity, 
        'Дата на транзакция'
      )}
      ${renderFieldWithHighlight(
        bankSection.beneficiary, 
        matchIndicators.clientNameMatch, 
        'Бенефициент'
      )}
    </div>
  `;
}
```

### 3. Scenario Code Badges with Tooltips

```javascript
function renderScenarioBadge(scenarioInfo) {
  if (!scenarioInfo) return '';
  
  return `
    <span 
      class="scenario-badge" 
      style="background-color: ${scenarioInfo.badgeColor}; color: white; padding: 2px 8px; border-radius: 12px; font-size: 0.75em;"
      title="${scenarioInfo.description}"
      data-tooltip="${scenarioInfo.description}"
    >
      ${scenarioInfo.code}
    </span>
  `;
}
```

### 4. Complete 4-Section Layout

```javascript
function renderComprehensiveMatch(match) {
  return `
    <div class="comprehensive-match-card">
      <!-- Header with confidence and scenario -->
      <div class="match-header">
        <div class="match-id">Match #${match.matchId}</div>
        ${renderConfidenceIndicator(match.confidenceLevel, match.confidenceScore)}
        ${renderScenarioBadge(match.scenarioInfo)}
        <div class="store-location">${match.storeLocation}</div>
      </div>
      
      <!-- 4 Sections Grid -->
      <div class="sections-grid">
        <!-- Bank Section -->
        <div class="section bank-section">
          <h4>🏦 БАНКА</h4>
          ${renderFieldWithHighlight(match.bankSection.storeName, match.matchIndicators.storeLocationMatch, 'Магазин')}
          ${renderFieldWithHighlight(match.bankSection.transactionDate, match.matchIndicators.dateProximity, 'Дата на транзакция')}
          ${renderFieldWithHighlight(match.bankSection.bankAmount, match.matchIndicators.amountMatch, 'Банкова сума')}
          ${renderFieldWithHighlight(match.bankSection.beneficiary, match.matchIndicators.clientNameMatch, 'Бенефициент')}
          ${renderFieldWithHighlight(match.bankSection.paymentReference, match.matchIndicators.invoiceNumberMatch, 'Основание за плащане')}
        </div>
        
        <!-- Invoice Section -->
        <div class="section invoice-section">
          <h4>📄 ФАКТУРИ</h4>
          ${renderFieldWithHighlight(match.invoiceSection.invoiceNumber, match.matchIndicators.invoiceNumberMatch, 'Фактура No')}
          ${renderFieldWithHighlight(match.invoiceSection.invoiceDate, match.matchIndicators.dateProximity, 'Факт. дата')}
          ${renderFieldWithHighlight(match.invoiceSection.amount, match.matchIndicators.amountMatch, 'Сума')}
          ${renderFieldWithHighlight(match.invoiceSection.paymentType, false, 'Вид плащане')}
          ${renderFieldWithHighlight(match.invoiceSection.orderNumber, true, 'Order Number')}
        </div>
        
        <!-- Order Section -->
        <div class="section order-section">
          <h4>📋 ПОРЪЧКА</h4>
          ${match.orderSection ? `
            ${renderFieldWithHighlight(match.orderSection.documentNumber, true, 'Док. No')}
            ${renderFieldWithHighlight(match.orderSection.documentDate, match.matchIndicators.dateProximity, 'Док. дата')}
            ${renderFieldWithHighlight(match.orderSection.amount, match.matchIndicators.amountMatch, 'Сума')}
            ${renderFieldWithHighlight(match.orderSection.contractorName, match.matchIndicators.clientNameMatch, 'Наименование-контрагент')}
            ${renderFieldWithHighlight(match.orderSection.warehouseName, match.matchIndicators.storeLocationMatch, 'Склад поръч. име')}
          ` : '<p>No order data available</p>'}
        </div>
        
        <!-- Expedition Section -->
        <div class="section expedition-section">
          <h4>🚚 ЕБ</h4>
          ${match.expeditionSection ? `
            ${renderFieldWithHighlight(match.expeditionSection.documentNumber, true, 'Док. No')}
            ${renderFieldWithHighlight(match.expeditionSection.documentDate, match.matchIndicators.dateProximity, 'Док. дата')}
            ${renderFieldWithHighlight(match.expeditionSection.amount, match.matchIndicators.amountMatch, 'Сума')}
            ${renderFieldWithHighlight(match.expeditionSection.contractorName, match.matchIndicators.clientNameMatch, 'Наименование-контрагент')}
            <div class="expedition-note">${match.expeditionSection.expeditionNote}</div>
          ` : '<p>No expedition data available</p>'}
        </div>
      </div>
    </div>
  `;
}
```

### 5. CSS Styles for Highlighting

```css
.field-exact-match {
  background-color: #d4edda;
  border: 2px solid #28a745;
  border-radius: 4px;
  padding: 4px;
}

.field-exact-match .match-icon {
  color: #28a745;
  font-weight: bold;
  margin-left: 8px;
}

.confidence-indicator {
  display: flex;
  align-items: center;
  gap: 4px;
  font-weight: bold;
}

.scenario-badge {
  cursor: help;
  transition: opacity 0.2s;
}

.scenario-badge:hover {
  opacity: 0.8;
}

.sections-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
  margin-top: 16px;
}

.section {
  border: 1px solid #dee2e6;
  border-radius: 8px;
  padding: 16px;
}

.bank-section { border-left: 4px solid #007bff; }
.invoice-section { border-left: 4px solid #28a745; }
.order-section { border-left: 4px solid #fd7e14; }
.expedition-section { border-left: 4px solid #6f42c1; }
```

## Integration Steps

1. **Replace existing match endpoint** calls with `/api/matches/comprehensive`
2. **Implement the 4-section layout** using the provided grid structure
3. **Add confidence indicators** using the emoji and color system
4. **Implement field highlighting** based on `matchIndicators` flags
5. **Add scenario badges** with tooltips for business rule explanations
6. **Style exact matches** with green borders and checkmarks

## Benefits

✅ **Exact Match Highlighting**: Users immediately see which fields match perfectly  
✅ **Confidence Scoring**: Color-coded indicators show match reliability  
✅ **Scenario Tooltips**: Business rules are explained in user-friendly language  
✅ **Complete Data**: All 4 sections populated from linked bank/invoice/order/expedition data  
✅ **Visual Hierarchy**: Clear sectioning makes complex data easy to understand 