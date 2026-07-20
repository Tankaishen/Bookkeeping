package statistics

import (
	"bookkeeping/internal/common"
	"bookkeeping/internal/models"

	"gorm.io/gorm"
)

// Service handles statistics business logic.
type Service struct {
	db *gorm.DB
}

// NewService creates a new statistics Service.
func NewService(db *gorm.DB) *Service {
	return &Service{db: db}
}

// StatQuery holds the query parameters for statistics endpoints.
type StatQuery struct {
	StartDate   string `form:"start"`
	EndDate     string `form:"end"`
	Type        string `form:"type"`
	Currency    string `form:"currency"`
	Granularity string `form:"granularity"`
	Limit       int    `form:"limit"`
	Level       int    `form:"level"`
}

// SummaryResult holds the summary statistics response.
type SummaryResult struct {
	TotalIncome  float64 `json:"total_income"`
	TotalExpense float64 `json:"total_expense"`
	Balance      float64 `json:"balance"`
}

// CategoryResult holds a single category statistics entry.
type CategoryResult struct {
	CategoryID   *uint   `json:"category_id"`
	CategoryName string  `json:"category_name"`
	Total        float64 `json:"total"`
	Percentage   float64 `json:"percentage"`
}

// TrendResult holds a single period trend entry.
type TrendResult struct {
	Period  string  `json:"period"`
	Income  float64 `json:"income"`
	Expense float64 `json:"expense"`
}

// CompareResult holds a single month comparison entry.
type CompareResult struct {
	Month   string  `json:"month"`
	Income  float64 `json:"income"`
	Expense float64 `json:"expense"`
}

// TopResult holds a single top category entry.
type TopResult struct {
	CategoryID   *uint   `json:"category_id"`
	CategoryName string  `json:"category_name"`
	Total        float64 `json:"total"`
}

// baseQuery builds a filtered query for bills in the given ledger.
// GORM's default scope automatically excludes soft-deleted records (deleted_at IS NULL).
func (s *Service) baseQuery(ledgerID uint, q StatQuery) *gorm.DB {
	query := s.db.Model(&models.Bill{}).Where("bills.ledger_id = ?", ledgerID)

	if q.StartDate != "" {
		query = query.Where("bills.bill_date >= ?", q.StartDate)
	}
	if q.EndDate != "" {
		query = query.Where("bills.bill_date <= ?", q.EndDate)
	}
	if q.Type != "" {
		query = query.Where("bills.type = ?", q.Type)
	}
	if q.Currency != "" {
		query = query.Where("bills.currency = ?", q.Currency)
	}

	return query
}

// checkMembership verifies that the user is a member of the ledger.
func (s *Service) checkMembership(ledgerID, userID uint) error {
	var count int64
	err := s.db.Model(&models.LedgerMember{}).
		Where("ledger_id = ? AND user_id = ?", ledgerID, userID).
		Count(&count).Error
	if err != nil {
		return err
	}
	if count == 0 {
		return common.ErrNotLedgerMember
	}
	return nil
}

// Summary returns total income, total expense, and balance for the ledger.
func (s *Service) Summary(userID, ledgerID uint, q StatQuery) (*SummaryResult, error) {
	if err := s.checkMembership(ledgerID, userID); err != nil {
		return nil, err
	}

	query := s.baseQuery(ledgerID, q)

	var result SummaryResult
	err := query.Select(
		"COALESCE(SUM(CASE WHEN type = 'income' THEN amount ELSE 0 END), 0) as total_income, " +
			"COALESCE(SUM(CASE WHEN type = 'expense' THEN amount ELSE 0 END), 0) as total_expense",
	).Scan(&result).Error
	if err != nil {
		return nil, err
	}

	result.Balance = result.TotalIncome - result.TotalExpense
	return &result, nil
}

// ByCategory returns spending grouped by category with percentages.
// Supports hierarchical rollup via q.Level (same logic as Top).
func (s *Service) ByCategory(userID, ledgerID uint, q StatQuery) ([]CategoryResult, error) {
	if err := s.checkMembership(ledgerID, userID); err != nil {
		return nil, err
	}

	query := s.baseQuery(ledgerID, q)
	results := make([]CategoryResult, 0)

	var err error
	switch q.Level {
	case 1:
		err = query.
			Select("CASE c1.level WHEN 1 THEN c1.id WHEN 2 THEN c2.id ELSE c3.id END as category_id, CASE c1.level WHEN 1 THEN c1.name WHEN 2 THEN c2.name ELSE c3.name END as category_name, SUM(bills.amount) as total").
			Joins("LEFT JOIN categories c1 ON c1.id = bills.category_id").
			Joins("LEFT JOIN categories c2 ON c2.id = c1.parent_id").
			Joins("LEFT JOIN categories c3 ON c3.id = c2.parent_id").
			Where("bills.category_id IS NOT NULL").
			Group("category_id, category_name").
			Order("total DESC").
			Scan(&results).Error
	case 2:
		err = query.
			Select("CASE c1.level WHEN 2 THEN c1.id ELSE c2.id END as category_id, CASE c1.level WHEN 2 THEN c1.name ELSE c2.name END as category_name, SUM(bills.amount) as total").
			Joins("LEFT JOIN categories c1 ON c1.id = bills.category_id").
			Joins("LEFT JOIN categories c2 ON c2.id = c1.parent_id").
			Where("bills.category_id IS NOT NULL").
			Where("c1.level >= 2").
			Group("category_id, category_name").
			Order("total DESC").
			Scan(&results).Error
	case 3:
		err = query.
			Select("bills.category_id as category_id, COALESCE(categories.name, '') as category_name, SUM(bills.amount) as total").
			Joins("LEFT JOIN categories ON categories.id = bills.category_id").
			Where("categories.level = 3").
			Group("bills.category_id, categories.name").
			Order("total DESC").
			Scan(&results).Error
	default:
		err = query.
			Select("bills.category_id, COALESCE(categories.name, '') as category_name, SUM(bills.amount) as total").
			Joins("LEFT JOIN categories ON categories.id = bills.category_id").
			Group("bills.category_id, categories.name").
			Order("total DESC").
			Scan(&results).Error
	}
	if err != nil {
		return nil, err
	}

	// Calculate percentages.
	var grandTotal float64
	for _, r := range results {
		grandTotal += r.Total
	}
	if grandTotal > 0 {
		for i := range results {
			results[i].Percentage = results[i].Total / grandTotal * 100
		}
	}

	return results, nil
}

// Trend returns income and expense aggregated by time period based on granularity.
func (s *Service) Trend(userID, ledgerID uint, q StatQuery) ([]TrendResult, error) {
	if err := s.checkMembership(ledgerID, userID); err != nil {
		return nil, err
	}

	format := dateFormat(q.Granularity)
	query := s.baseQuery(ledgerID, q)

	results := make([]TrendResult, 0)
	err := query.
		Select("DATE_FORMAT(bill_date, '"+format+"') as period, "+
			"COALESCE(SUM(CASE WHEN type = 'income' THEN amount ELSE 0 END), 0) as income, "+
			"COALESCE(SUM(CASE WHEN type = 'expense' THEN amount ELSE 0 END), 0) as expense").
		Group("period").
		Order("period").
		Scan(&results).Error
	if err != nil {
		return nil, err
	}

	return results, nil
}

// Compare returns monthly income vs expense comparison.
func (s *Service) Compare(userID, ledgerID uint, q StatQuery) ([]CompareResult, error) {
	if err := s.checkMembership(ledgerID, userID); err != nil {
		return nil, err
	}

	query := s.baseQuery(ledgerID, q)

	results := make([]CompareResult, 0)
	err := query.
		Select("DATE_FORMAT(bill_date, '%Y-%m') as month, "+
			"COALESCE(SUM(CASE WHEN type = 'income' THEN amount ELSE 0 END), 0) as income, "+
			"COALESCE(SUM(CASE WHEN type = 'expense' THEN amount ELSE 0 END), 0) as expense").
		Group("month").
		Order("month").
		Scan(&results).Error
	if err != nil {
		return nil, err
	}

	return results, nil
}

// Top returns the top N categories by total amount.
// When level is specified, expenses are rolled up to the requested hierarchy level:
//   - Level 1: all expenses grouped by their top-level ancestor category
//   - Level 2: expenses at level 2+3 grouped by their level-2 ancestor
//   - Level 3: only expenses directly tagged at level 3
func (s *Service) Top(userID, ledgerID uint, q StatQuery) ([]TopResult, error) {
	if err := s.checkMembership(ledgerID, userID); err != nil {
		return nil, err
	}

	limit := q.Limit
	if limit <= 0 {
		limit = 10
	}

	query := s.baseQuery(ledgerID, q)
	results := make([]TopResult, 0)

	var err error
	switch q.Level {
	case 1:
		// Roll up all expenses to their level-1 ancestor.
		// c1 = the bill's direct category
		// c2 = c1's parent
		// c3 = c2's parent (grandparent of c1)
		err = query.
			Select("CASE c1.level WHEN 1 THEN c1.id WHEN 2 THEN c2.id ELSE c3.id END as category_id, CASE c1.level WHEN 1 THEN c1.name WHEN 2 THEN c2.name ELSE c3.name END as category_name, SUM(bills.amount) as total").
			Joins("LEFT JOIN categories c1 ON c1.id = bills.category_id").
			Joins("LEFT JOIN categories c2 ON c2.id = c1.parent_id").
			Joins("LEFT JOIN categories c3 ON c3.id = c2.parent_id").
			Where("bills.category_id IS NOT NULL").
			Group("category_id, category_name").
			Order("total DESC").
			Limit(limit).
			Scan(&results).Error
	case 2:
		// Roll up level 2+3 expenses to their level-2 ancestor.
		// c1 = the bill's direct category
		// c2 = c1's parent
		err = query.
			Select("CASE c1.level WHEN 2 THEN c1.id ELSE c2.id END as category_id, CASE c1.level WHEN 2 THEN c1.name ELSE c2.name END as category_name, SUM(bills.amount) as total").
			Joins("LEFT JOIN categories c1 ON c1.id = bills.category_id").
			Joins("LEFT JOIN categories c2 ON c2.id = c1.parent_id").
			Where("bills.category_id IS NOT NULL").
			Where("c1.level >= 2").
			Group("category_id, category_name").
			Order("total DESC").
			Limit(limit).
			Scan(&results).Error
	case 3:
		// Only expenses directly tagged at level 3.
		err = query.
			Select("bills.category_id as category_id, COALESCE(categories.name, '') as category_name, SUM(bills.amount) as total").
			Joins("LEFT JOIN categories ON categories.id = bills.category_id").
			Where("categories.level = 3").
			Group("bills.category_id, categories.name").
			Order("total DESC").
			Limit(limit).
			Scan(&results).Error
	default:
		// No level filter: group by the bill's direct category.
		err = query.
			Select("bills.category_id, COALESCE(categories.name, '') as category_name, SUM(bills.amount) as total").
			Joins("LEFT JOIN categories ON categories.id = bills.category_id").
			Group("bills.category_id, categories.name").
			Order("total DESC").
			Limit(limit).
			Scan(&results).Error
	}

	if err != nil {
		return nil, err
	}

	return results, nil
}

// dateFormat returns the MySQL DATE_FORMAT string for the given granularity.
func dateFormat(granularity string) string {
	switch granularity {
	case "day":
		return "%Y-%m-%d"
	case "week":
		return "%x-W%v"
	case "month":
		return "%Y-%m"
	default:
		return "%Y-%m"
	}
}
