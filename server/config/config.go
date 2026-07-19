package config

import (
	"os"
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

	return cfg, nil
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
