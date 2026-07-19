package storage

import (
	"fmt"
	"io"
	"mime/multipart"
	"os"
	"path/filepath"
	"strings"
	"time"

	"bookkeeping/config"
)

// allowedExtensions lists the permitted file extensions for upload.
var allowedExtensions = map[string]bool{
	".jpg":  true,
	".jpeg": true,
	".png":  true,
	".gif":  true,
	".webp": true,
}

// Storage handles local file storage operations.
type Storage struct {
	cfg config.StorageConfig
}

// New creates a new Storage instance and ensures the local upload directory exists.
func New(cfg config.StorageConfig) (*Storage, error) {
	if cfg.LocalPath == "" {
		cfg.LocalPath = "./uploads"
	}
	if cfg.MaxSizeMB <= 0 {
		cfg.MaxSizeMB = 10
	}

	if err := os.MkdirAll(cfg.LocalPath, 0o755); err != nil {
		return nil, fmt.Errorf("failed to create upload directory: %w", err)
	}

	return &Storage{cfg: cfg}, nil
}

// Save copies the uploaded file to local storage with a nano-timestamp name
// and returns the public URL path (e.g. "/uploads/1234567890123456789.jpg").
func (s *Storage) Save(file multipart.File, filename string) (string, error) {
	ext := strings.ToLower(filepath.Ext(filename))
	name := fmt.Sprintf("%d%s", time.Now().UnixNano(), ext)

	dst := filepath.Join(s.cfg.LocalPath, name)
	out, err := os.Create(dst)
	if err != nil {
		return "", fmt.Errorf("failed to create file: %w", err)
	}
	defer out.Close()

	if _, err := io.Copy(out, file); err != nil {
		return "", fmt.Errorf("failed to write file: %w", err)
	}

	return "/uploads/" + name, nil
}

// Delete removes a file from local storage given its public URL path.
func (s *Storage) Delete(url string) error {
	// Strip the "/uploads/" prefix to get the filename.
	name := strings.TrimPrefix(url, "/uploads/")
	if name == "" || name == url {
		return fmt.Errorf("invalid file url: %s", url)
	}

	// Prevent path traversal.
	name = filepath.Base(name)

	path := filepath.Join(s.cfg.LocalPath, name)
	if err := os.Remove(path); err != nil && !os.IsNotExist(err) {
		return fmt.Errorf("failed to delete file: %w", err)
	}
	return nil
}

// ValidateFile checks that the uploaded file meets size and extension constraints.
func (s *Storage) ValidateFile(header *multipart.FileHeader, maxSizeMB int64) error {
	// Check file size.
	maxBytes := maxSizeMB * 1024 * 1024
	if header.Size > maxBytes {
		return fmt.Errorf("file size %d exceeds maximum %dMB", header.Size, maxSizeMB)
	}

	// Check extension.
	ext := strings.ToLower(filepath.Ext(header.Filename))
	if !allowedExtensions[ext] {
		return fmt.Errorf("file type %s is not allowed; permitted types: .jpg, .jpeg, .png, .gif, .webp", ext)
	}

	return nil
}
