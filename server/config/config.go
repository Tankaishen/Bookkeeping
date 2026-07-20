package config

import (
	"os"
	"strconv"
	"time"

	"gopkg.in/yaml.v3"
)

type Config struct {
	Server   ServerConfig   `yaml:"server"`
	Database DatabaseConfig `yaml:"database"`
	JWT      JWTConfig      `yaml:"jwt"`
	OAuth    OAuthConfig    `yaml:"oauth"`
	Storage  StorageConfig  `yaml:"storage"`
}

type ServerConfig struct {
	Port  int    `yaml:"port"`
	Mode  string `yaml:"mode"` // debug, release, test
	Debug bool   `yaml:"debug"`
}

type DatabaseConfig struct {
	Host     string `yaml:"host"`
	Port     int    `yaml:"port"`
	User     string `yaml:"user"`
	Password string `yaml:"password"`
	DBName   string `yaml:"dbname"`
	Charset  string `yaml:"charset"`
}

type JWTConfig struct {
	Secret        string        `yaml:"secret"`
	AccessExpiry  time.Duration `yaml:"access_expiry"`
	RefreshExpiry time.Duration `yaml:"refresh_expiry"`
}

type OAuthConfig struct {
	GitHub OAuthProvider `yaml:"github"`
	WeChat OAuthProvider `yaml:"wechat"`
}

type OAuthProvider struct {
	ClientID     string `yaml:"client_id"`
	ClientSecret string `yaml:"client_secret"`
	RedirectURL  string `yaml:"redirect_url"`
}

type StorageConfig struct {
	Type      string `yaml:"type"` // local, oss
	LocalPath string `yaml:"local_path"`
	MaxSizeMB int    `yaml:"max_size_mb"`
}

func Load(path string) (*Config, error) {
	cfg := defaultConfig()

	data, err := os.ReadFile(path)
	if err != nil {
		if os.IsNotExist(err) {
			return cfg, nil
		}
		return nil, err
	}

	if err := yaml.Unmarshal(data, cfg); err != nil {
		return nil, err
	}

	applyEnvOverrides(cfg)

	return cfg, nil
}

// applyEnvOverrides checks environment variables and overrides config values if set.
func applyEnvOverrides(cfg *Config) {
	if v := os.Getenv("DB_HOST"); v != "" {
		cfg.Database.Host = v
	}
	if v := os.Getenv("DB_PORT"); v != "" {
		if port, err := strconv.Atoi(v); err == nil {
			cfg.Database.Port = port
		}
	}
	if v := os.Getenv("DB_USER"); v != "" {
		cfg.Database.User = v
	}
	if v := os.Getenv("DB_PASSWORD"); v != "" {
		cfg.Database.Password = v
	}
	if v := os.Getenv("DB_NAME"); v != "" {
		cfg.Database.DBName = v
	}
	if v := os.Getenv("JWT_SECRET"); v != "" {
		cfg.JWT.Secret = v
	}
	if v := os.Getenv("SERVER_PORT"); v != "" {
		if port, err := strconv.Atoi(v); err == nil {
			cfg.Server.Port = port
		}
	}
}

func defaultConfig() *Config {
	return &Config{
		Server: ServerConfig{
			Port:  8080,
			Mode:  "debug",
			Debug: true,
		},
		Database: DatabaseConfig{
			Host:    "localhost",
			Port:    3306,
			User:    "root",
			Password: "",
			DBName:  "bookkeeping",
			Charset: "utf8mb4",
		},
		JWT: JWTConfig{
			Secret:        "change-me-in-production",
			AccessExpiry:  2 * time.Hour,
			RefreshExpiry: 7 * 24 * time.Hour,
		},
		OAuth: OAuthConfig{
			GitHub: OAuthProvider{},
			WeChat: OAuthProvider{},
		},
		Storage: StorageConfig{
			Type:      "local",
			LocalPath: "./uploads",
			MaxSizeMB: 10,
		},
	}
}
