package auth

import (
	"errors"
	"fmt"
	"regexp"
	"strings"

	"bookkeeping/config"
	"bookkeeping/internal/models"
	jwtPkg "bookkeeping/pkg/jwt"

	"golang.org/x/crypto/bcrypt"
	"gorm.io/gorm"
)

var (
	ErrUserExists      = errors.New("username or email already exists")
	ErrInvalidCreds    = errors.New("invalid username or password")
	ErrUserDisabled    = errors.New("user account is disabled")
	ErrInvalidToken    = errors.New("invalid or expired token")
	ErrInvalidInput    = errors.New("invalid input")

	emailRegex = regexp.MustCompile(`^[a-zA-Z0-9._%+\-]+@[a-zA-Z0-9.\-]+\.[a-zA-Z]{2,}$`)
)

// Service handles authentication business logic.
type Service struct {
	repo *Repository
	cfg  *config.Config
}

// NewService creates a new auth Service.
func NewService(repo *Repository, cfg *config.Config) *Service {
	return &Service{repo: repo, cfg: cfg}
}

// RegisterInput holds the registration request data.
type RegisterInput struct {
	Username string `json:"username" binding:"required"`
	Password string `json:"password" binding:"required"`
	Email    string `json:"email" binding:"required"`
}

// LoginInput holds the login request data.
type LoginInput struct {
	Username string `json:"username" binding:"required"`
	Password string `json:"password" binding:"required"`
}

// RefreshInput holds the refresh token request data.
type RefreshInput struct {
	RefreshToken string `json:"refresh_token" binding:"required"`
}

// UpdateProfileInput holds the profile update request data.
type UpdateProfileInput struct {
	Email     *string `json:"email"`
	AvatarURL *string `json:"avatar_url"`
}

// TokenResponse holds the token pair returned on auth success.
type TokenResponse struct {
	AccessToken  string `json:"access_token"`
	RefreshToken string `json:"refresh_token"`
	TokenType    string `json:"token_type"`
}

// Register creates a new user with a default ledger and categories.
func (s *Service) Register(input RegisterInput) (*models.User, *TokenResponse, error) {
	if err := validateRegisterInput(input.Username, input.Password, input.Email); err != nil {
		return nil, nil, err
	}

	// Check if username exists
	if _, err := s.repo.FindUserByUsername(input.Username); err == nil {
		return nil, nil, ErrUserExists
	} else if !errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, nil, fmt.Errorf("database error: %w", err)
	}

	// Check if email exists
	if _, err := s.repo.FindUserByEmail(input.Email); err == nil {
		return nil, nil, ErrUserExists
	} else if !errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, nil, fmt.Errorf("database error: %w", err)
	}

	// Hash password
	hash, err := hashPassword(input.Password)
	if err != nil {
		return nil, nil, fmt.Errorf("failed to hash password: %w", err)
	}

	// Create user and default ledger in a transaction
	user := &models.User{
		Username:     input.Username,
		Email:        input.Email,
		PasswordHash: hash,
		Status:       1,
	}
	err = s.repo.DB().Transaction(func(tx *gorm.DB) error {
		if err := s.repo.CreateUserTx(tx, user); err != nil {
			return fmt.Errorf("failed to create user: %w", err)
		}
		if err := s.createDefaultLedger(tx, user.ID); err != nil {
			return fmt.Errorf("failed to create default ledger: %w", err)
		}
		return nil
	})
	if err != nil {
		return nil, nil, err
	}

	// Generate tokens
	tokenResp, err := s.generateTokens(user)
	if err != nil {
		return nil, nil, err
	}

	return user, tokenResp, nil
}

// Login authenticates a user by username and password.
func (s *Service) Login(input LoginInput) (*models.User, *TokenResponse, error) {
	user, err := s.repo.FindUserByUsername(input.Username)
	if err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			return nil, nil, ErrInvalidCreds
		}
		return nil, nil, fmt.Errorf("database error: %w", err)
	}

	if !verifyPassword(user.PasswordHash, input.Password) {
		return nil, nil, ErrInvalidCreds
	}

	if user.Status != 1 {
		return nil, nil, ErrUserDisabled
	}

	tokenResp, err := s.generateTokens(user)
	if err != nil {
		return nil, nil, err
	}

	return user, tokenResp, nil
}

// RefreshToken validates a refresh token and issues a new token pair.
func (s *Service) RefreshToken(refreshToken string) (*TokenResponse, error) {
	claims, err := jwtPkg.ParseToken(refreshToken, s.cfg.JWT.Secret)
	if err != nil {
		return nil, ErrInvalidToken
	}

	if claims.TokenType != "refresh" {
		return nil, ErrInvalidToken
	}

	user, err := s.repo.FindUserByID(claims.UserID)
	if err != nil {
		return nil, ErrInvalidToken
	}

	if user.Status != 1 {
		return nil, ErrUserDisabled
	}

	return s.generateTokens(user)
}

// GetProfile returns the user profile by ID.
func (s *Service) GetProfile(userID uint) (*models.User, error) {
	user, err := s.repo.FindUserByID(userID)
	if err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			return nil, errors.New("user not found")
		}
		return nil, fmt.Errorf("database error: %w", err)
	}
	return user, nil
}

// UpdateProfile updates the user's email and/or avatar.
func (s *Service) UpdateProfile(userID uint, input UpdateProfileInput) (*models.User, error) {
	user, err := s.repo.FindUserByID(userID)
	if err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			return nil, errors.New("user not found")
		}
		return nil, fmt.Errorf("database error: %w", err)
	}

	if input.Email != nil {
		email := strings.TrimSpace(*input.Email)
		if !isValidEmail(email) {
			return nil, fmt.Errorf("%w: invalid email", ErrInvalidInput)
		}
		// Check email uniqueness
		existing, err := s.repo.FindUserByEmail(email)
		if err != nil && !errors.Is(err, gorm.ErrRecordNotFound) {
			return nil, fmt.Errorf("database error: %w", err)
		}
		if err == nil && existing.ID != userID {
			return nil, ErrUserExists
		}
		user.Email = email
	}

	if input.AvatarURL != nil {
		user.AvatarURL = *input.AvatarURL
	}

	if err := s.repo.UpdateUser(user); err != nil {
		return nil, fmt.Errorf("failed to update user: %w", err)
	}

	return user, nil
}

// createDefaultLedger creates the default personal ledger with categories for a new user.
func (s *Service) createDefaultLedger(tx *gorm.DB, userID uint) error {
	ledger := &models.Ledger{
		Name:    "默认账本",
		OwnerID: userID,
		Type:    "personal",
	}
	if err := s.repo.CreateLedgerTx(tx, ledger); err != nil {
		return err
	}

	// Add user as admin member
	member := &models.LedgerMember{
		LedgerID: ledger.ID,
		UserID:   userID,
		Role:     "admin",
	}
	if err := s.repo.CreateLedgerMemberTx(tx, member); err != nil {
		return err
	}

	// Create default categories with parent-child relationships
	return s.createDefaultCategories(tx, ledger.ID)
}

// createDefaultCategories creates the default expense and income categories
// with proper parent-child relationships for a ledger.
func (s *Service) createDefaultCategories(tx *gorm.DB, ledgerID uint) error {
	type parentDef struct {
		name     string
		catType  string
		children []string
	}

	parents := []parentDef{
		{"餐饮", "expense", []string{"早餐", "午餐", "晚餐", "零食", "饮料"}},
		{"交通", "expense", []string{"公交", "地铁", "打车", "加油", "停车"}},
		{"购物", "expense", []string{"日用品", "服饰", "数码", "家居"}},
		{"居住", "expense", []string{"房租", "水电", "物业", "维修"}},
		{"娱乐", "expense", []string{"电影", "游戏", "旅行", "运动"}},
		{"医疗", "expense", []string{"挂号", "药品", "体检"}},
		{"教育", "expense", []string{"书籍", "课程", "培训"}},
		{"其他", "expense", nil},
		{"工资", "income", nil},
		{"奖金", "income", nil},
		{"兼职", "income", nil},
		{"投资", "income", []string{"股票", "基金", "利息"}},
		{"红包", "income", nil},
		{"报销", "income", nil},
		{"其他", "income", nil},
	}

	sortOrder := 0
	for _, p := range parents {
		sortOrder++
		parent := &models.Category{
			LedgerID:  ledgerID,
			Name:      p.name,
			Level:     1,
			Type:      p.catType,
			SortOrder: sortOrder,
			IsDefault: 1,
		}
		if err := s.repo.CreateCategoryTx(tx, parent); err != nil {
			return err
		}

		// Create children
		for i, childName := range p.children {
			parentID := parent.ID
			child := &models.Category{
				LedgerID:  ledgerID,
				Name:      childName,
				ParentID:  &parentID,
				Level:     2,
				Type:      p.catType,
				SortOrder: i + 1,
				IsDefault: 1,
			}
			if err := s.repo.CreateCategoryTx(tx, child); err != nil {
				return err
			}
		}
	}

	return nil
}

// generateTokens creates a token pair for the user.
func (s *Service) generateTokens(user *models.User) (*TokenResponse, error) {
	accessToken, refreshToken, err := jwtPkg.GenerateTokenPair(user.ID, user.Username, s.cfg.JWT)
	if err != nil {
		return nil, fmt.Errorf("failed to generate tokens: %w", err)
	}
	return &TokenResponse{
		AccessToken:  accessToken,
		RefreshToken: refreshToken,
		TokenType:    "Bearer",
	}, nil
}

// --- Helper functions ---

func hashPassword(password string) (string, error) {
	bytes, err := bcrypt.GenerateFromPassword([]byte(password), bcrypt.DefaultCost)
	if err != nil {
		return "", err
	}
	return string(bytes), nil
}

func verifyPassword(hash, password string) bool {
	if hash == "" {
		return false
	}
	err := bcrypt.CompareHashAndPassword([]byte(hash), []byte(password))
	return err == nil
}

func validateRegisterInput(username, password, email string) error {
	username = strings.TrimSpace(username)
	if username == "" {
		return fmt.Errorf("%w: username is required", ErrInvalidInput)
	}
	if len(username) < 3 {
		return fmt.Errorf("%w: username must be at least 3 characters", ErrInvalidInput)
	}
	if len(password) < 6 {
		return fmt.Errorf("%w: password must be at least 6 characters", ErrInvalidInput)
	}
	if !isValidEmail(email) {
		return fmt.Errorf("%w: invalid email format", ErrInvalidInput)
	}
	return nil
}

func isValidEmail(email string) bool {
	if email == "" {
		return false
	}
	return emailRegex.MatchString(email)
}
