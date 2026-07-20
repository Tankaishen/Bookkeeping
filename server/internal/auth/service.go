package auth

import (
	"crypto/rand"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"log"
	"net/http"
	"net/url"
	"regexp"
	"strings"
	"time"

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

// httpClient is a shared HTTP client with a 15 second timeout for OAuth API calls.
var httpClient = &http.Client{
	Timeout: 15 * time.Second,
}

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

// ChangePasswordInput holds the password change request data.
type ChangePasswordInput struct {
	OldPassword string `json:"old_password" binding:"required"`
	NewPassword string `json:"new_password" binding:"required,min=6"`
}

// ChangePassword verifies the old password and sets a new one.
func (s *Service) ChangePassword(userID uint, input ChangePasswordInput) error {
	user, err := s.repo.FindUserByID(userID)
	if err != nil {
		if errors.Is(err, gorm.ErrRecordNotFound) {
			return errors.New("user not found")
		}
		return fmt.Errorf("database error: %w", err)
	}

	if user.PasswordHash == "" {
		return fmt.Errorf("%w: account uses third-party login, no password set", ErrInvalidInput)
	}

	if err := bcrypt.CompareHashAndPassword([]byte(user.PasswordHash), []byte(input.OldPassword)); err != nil {
		return fmt.Errorf("%w: old password is incorrect", ErrInvalidCreds)
	}

	hash, err := bcrypt.GenerateFromPassword([]byte(input.NewPassword), bcrypt.DefaultCost)
	if err != nil {
		return fmt.Errorf("failed to hash password: %w", err)
	}

	user.PasswordHash = string(hash)
	if err := s.repo.UpdateUser(user); err != nil {
		return fmt.Errorf("failed to update password: %w", err)
	}

	return nil
}

// --- OAuth ---

// oauthUserInfo holds normalized user info from an OAuth provider.
type oauthUserInfo struct {
	ProviderUserID string
	Username       string
	Email          string
	AvatarURL      string
}

var ErrUnsupportedProvider = errors.New("unsupported OAuth provider")
var ErrOAuthFailed         = errors.New("OAuth authentication failed")

// HandleOAuthCallback exchanges the authorization code for tokens, fetches user info
// from the provider, finds or creates a local user with OAuth binding, and returns a TokenResponse.
func (s *Service) HandleOAuthCallback(provider, code string) (*TokenResponse, error) {
	var info *oauthUserInfo
	var accessToken, refreshToken string
	var err error

	switch provider {
	case "github":
		info, accessToken, refreshToken, err = s.fetchGitHubUser(code)
	case "wechat":
		info, accessToken, refreshToken, err = s.fetchWeChatUser(code)
	default:
		return nil, ErrUnsupportedProvider
	}
	if err != nil {
		return nil, err
	}

	// Check if this OAuth binding already exists
	existingOAuth, err := s.repo.FindOAuthByProvider(provider, info.ProviderUserID)
	if err == nil {
		// Binding exists — log in as that user
		user, err := s.repo.FindUserByID(existingOAuth.UserID)
		if err != nil {
			return nil, fmt.Errorf("failed to find user: %w", err)
		}
		if user.Status != 1 {
			return nil, ErrUserDisabled
		}
		// Update stored tokens
		existingOAuth.AccessToken = accessToken
		existingOAuth.RefreshToken = refreshToken
		if err := s.repo.DB().Save(existingOAuth).Error; err != nil {
			log.Printf("failed to update OAuth tokens for user %d: %v", existingOAuth.UserID, err)
		}
		return s.generateTokens(user)
	}
	if !errors.Is(err, gorm.ErrRecordNotFound) {
		return nil, fmt.Errorf("database error: %w", err)
	}

	// Binding does not exist — try to link by email
	var user *models.User
	isNewUser := false

	if info.Email != "" {
		existingUser, err := s.repo.FindUserByEmail(info.Email)
		if err == nil {
			user = existingUser
		} else if !errors.Is(err, gorm.ErrRecordNotFound) {
			return nil, fmt.Errorf("database error: %w", err)
		}
	}

	if user == nil {
		// Create a new user
		isNewUser = true
		username := info.Username
		if username == "" {
			username = "user_" + randomHex(8)
		}
		// Ensure username uniqueness
		if _, err := s.repo.FindUserByUsername(username); err == nil {
			username = username + "_" + randomHex(4)
		}

		email := info.Email
		if email == "" {
			email = username + "@oauth.placeholder"
		}

		user = &models.User{
			Username:  username,
			Email:     email,
			AvatarURL: info.AvatarURL,
			Status:    1,
		}
	}

	// Create user (if new), OAuth binding, and default ledger in a transaction
	err = s.repo.DB().Transaction(func(tx *gorm.DB) error {
		if isNewUser {
			if err := s.repo.CreateUserTx(tx, user); err != nil {
				return fmt.Errorf("failed to create user: %w", err)
			}
			if err := s.createDefaultLedger(tx, user.ID); err != nil {
				return fmt.Errorf("failed to create default ledger: %w", err)
			}
		}

		oauthBinding := &models.UserOAuth{
			UserID:         user.ID,
			Provider:       provider,
			ProviderUserID: info.ProviderUserID,
			AccessToken:    accessToken,
			RefreshToken:   refreshToken,
		}
		if err := tx.Create(oauthBinding).Error; err != nil {
			return fmt.Errorf("failed to create OAuth binding: %w", err)
		}
		return nil
	})
	if err != nil {
		return nil, err
	}

	return s.generateTokens(user)
}

// fetchGitHubUser exchanges the code for a GitHub access token and fetches user info.
func (s *Service) fetchGitHubUser(code string) (*oauthUserInfo, string, string, error) {
	ghCfg := s.cfg.OAuth.GitHub

	// Exchange code for access token
	data := url.Values{
		"client_id":     {ghCfg.ClientID},
		"client_secret": {ghCfg.ClientSecret},
		"code":          {code},
		"redirect_uri":  {ghCfg.RedirectURL},
	}
	req, err := http.NewRequest("POST", "https://github.com/login/oauth/access_token", strings.NewReader(data.Encode()))
	if err != nil {
		return nil, "", "", fmt.Errorf("%w: %v", ErrOAuthFailed, err)
	}
	req.Header.Set("Content-Type", "application/x-www-form-urlencoded")
	req.Header.Set("Accept", "application/json")

	resp, err := httpClient.Do(req)
	if err != nil {
		return nil, "", "", fmt.Errorf("%w: %v", ErrOAuthFailed, err)
	}
	defer resp.Body.Close()

	body, err := io.ReadAll(resp.Body)
	if err != nil {
		return nil, "", "", fmt.Errorf("%w: %v", ErrOAuthFailed, err)
	}

	var tokenResp struct {
		AccessToken string `json:"access_token"`
		TokenType   string `json:"token_type"`
		Error       string `json:"error"`
	}
	if err := json.Unmarshal(body, &tokenResp); err != nil {
		return nil, "", "", fmt.Errorf("%w: invalid token response", ErrOAuthFailed)
	}
	if tokenResp.Error != "" || tokenResp.AccessToken == "" {
		return nil, "", "", fmt.Errorf("%w: %s", ErrOAuthFailed, tokenResp.Error)
	}

	// Fetch user info
	userReq, err := http.NewRequest("GET", "https://api.github.com/user", nil)
	if err != nil {
		return nil, "", "", fmt.Errorf("%w: %v", ErrOAuthFailed, err)
	}
	userReq.Header.Set("Authorization", "Bearer "+tokenResp.AccessToken)
	userReq.Header.Set("Accept", "application/json")

	userResp, err := httpClient.Do(userReq)
	if err != nil {
		return nil, "", "", fmt.Errorf("%w: %v", ErrOAuthFailed, err)
	}
	defer userResp.Body.Close()

	userBody, err := io.ReadAll(userResp.Body)
	if err != nil {
		return nil, "", "", fmt.Errorf("%w: %v", ErrOAuthFailed, err)
	}

	var ghUser struct {
		ID        int64  `json:"id"`
		Login     string `json:"login"`
		Email     string `json:"email"`
		AvatarURL string `json:"avatar_url"`
	}
	if err := json.Unmarshal(userBody, &ghUser); err != nil {
		return nil, "", "", fmt.Errorf("%w: invalid user response", ErrOAuthFailed)
	}

	info := &oauthUserInfo{
		ProviderUserID: fmt.Sprintf("%d", ghUser.ID),
		Username:       ghUser.Login,
		Email:          ghUser.Email,
		AvatarURL:      ghUser.AvatarURL,
	}
	return info, tokenResp.AccessToken, "", nil
}

// fetchWeChatUser exchanges the code for a WeChat access token and fetches user info.
func (s *Service) fetchWeChatUser(code string) (*oauthUserInfo, string, string, error) {
	wxCfg := s.cfg.OAuth.WeChat

	// Exchange code for access token
	tokenURL := fmt.Sprintf(
		"https://api.weixin.qq.com/sns/oauth2/access_token?appid=%s&secret=%s&code=%s&grant_type=authorization_code",
		url.QueryEscape(wxCfg.ClientID),
		url.QueryEscape(wxCfg.ClientSecret),
		url.QueryEscape(code),
	)
	resp, err := httpClient.Get(tokenURL)
	if err != nil {
		return nil, "", "", fmt.Errorf("%w: %v", ErrOAuthFailed, err)
	}
	defer resp.Body.Close()

	body, err := io.ReadAll(resp.Body)
	if err != nil {
		return nil, "", "", fmt.Errorf("%w: %v", ErrOAuthFailed, err)
	}

	var tokenResp struct {
		AccessToken  string `json:"access_token"`
		RefreshToken string `json:"refresh_token"`
		OpenID       string `json:"openid"`
		ErrCode      int    `json:"errcode"`
		ErrMsg       string `json:"errmsg"`
	}
	if err := json.Unmarshal(body, &tokenResp); err != nil {
		return nil, "", "", fmt.Errorf("%w: invalid token response", ErrOAuthFailed)
	}
	if tokenResp.ErrCode != 0 || tokenResp.AccessToken == "" {
		return nil, "", "", fmt.Errorf("%w: %s", ErrOAuthFailed, tokenResp.ErrMsg)
	}

	// Fetch user info
	userInfoURL := fmt.Sprintf(
		"https://api.weixin.qq.com/sns/userinfo?access_token=%s&openid=%s",
		url.QueryEscape(tokenResp.AccessToken),
		url.QueryEscape(tokenResp.OpenID),
	)
	userResp, err := httpClient.Get(userInfoURL)
	if err != nil {
		return nil, "", "", fmt.Errorf("%w: %v", ErrOAuthFailed, err)
	}
	defer userResp.Body.Close()

	userBody, err := io.ReadAll(userResp.Body)
	if err != nil {
		return nil, "", "", fmt.Errorf("%w: %v", ErrOAuthFailed, err)
	}

	var wxUser struct {
		OpenID   string `json:"openid"`
		Nickname string `json:"nickname"`
		HeadImg  string `json:"headimgurl"`
		ErrCode  int    `json:"errcode"`
		ErrMsg   string `json:"errmsg"`
	}
	if err := json.Unmarshal(userBody, &wxUser); err != nil {
		return nil, "", "", fmt.Errorf("%w: invalid user response", ErrOAuthFailed)
	}
	if wxUser.ErrCode != 0 {
		return nil, "", "", fmt.Errorf("%w: %s", ErrOAuthFailed, wxUser.ErrMsg)
	}

	info := &oauthUserInfo{
		ProviderUserID: wxUser.OpenID,
		Username:       wxUser.Nickname,
		Email:          "", // WeChat does not provide email
		AvatarURL:      wxUser.HeadImg,
	}
	return info, tokenResp.AccessToken, tokenResp.RefreshToken, nil
}

// GetOAuthBindings returns all OAuth bindings for a user.
func (s *Service) GetOAuthBindings(userID uint) ([]models.UserOAuth, error) {
	return s.repo.FindOAuthByUserID(userID)
}

// UnbindOAuth removes an OAuth binding for a user.
func (s *Service) UnbindOAuth(userID uint, provider string) error {
	return s.repo.DeleteOAuth(userID, provider)
}

// randomHex generates a random hex string of the given byte length.
func randomHex(n int) string {
	b := make([]byte, n)
	_, _ = rand.Read(b)
	return hex.EncodeToString(b)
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
		JoinedAt: time.Now(),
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
