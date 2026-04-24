#!/bin/bash

# Email Configuration Setup Script for Nimvara

echo "=========================================================="
echo "  📧 Nimvara Email Configuration Setup"
echo "=========================================================="
echo ""

# Check if .env already exists
if [ -f ".env" ]; then
    echo "⚠️  .env file already exists!"
    echo ""
    read -p "   Overwrite existing configuration? (y/n): " -n 1 -r
    echo ""
    if [[ ! $REPLY =~ ^[Yy]$ ]]; then
        echo "❌ Setup cancelled"
        exit 0
    fi
    echo ""
fi

echo "📝 Gmail App Password Setup Instructions:"
echo ""
echo "1. Go to: https://myaccount.google.com/apppasswords"
echo "2. Sign in with your Gmail account"
echo "3. Enable 2-Step Verification if not already enabled"
echo "4. Create App Password for 'Mail'"
echo "5. Copy the 16-character password"
echo ""
echo "=========================================================="
echo ""

# Prompt for email
read -p "Enter your Gmail address: " MAIL_USERNAME
echo ""

# Prompt for app password
read -sp "Enter your Gmail App Password (16 chars, no spaces): " MAIL_PASSWORD
echo ""
echo ""

# Prompt for from email (default to same as username)
read -p "Enter 'From' email address [$MAIL_USERNAME]: " MAIL_FROM
MAIL_FROM=${MAIL_FROM:-$MAIL_USERNAME}
echo ""

# Prompt for base URL
read -p "Enter application base URL [http://localhost:8080]: " APP_BASE_URL
APP_BASE_URL=${APP_BASE_URL:-http://localhost:8080}
echo ""

# Create .env file
cat > .env << EOF
# Nimvara Email Configuration
# Generated: $(date)

# Gmail SMTP Credentials
MAIL_USERNAME=$MAIL_USERNAME
MAIL_PASSWORD=$MAIL_PASSWORD
MAIL_FROM=$MAIL_FROM

# Application Settings
APP_BASE_URL=$APP_BASE_URL
EOF

echo "=========================================================="
echo "  ✅ Email Configuration Complete!"
echo "=========================================================="
echo ""
echo "Configuration saved to: .env"
echo ""
echo "Next steps:"
echo "  1. Start application: ./run.sh"
echo "  2. Sign up with a real email: http://localhost:8080/signup"
echo "  3. Check your inbox for verification email"
echo ""
echo "⚠️  Security Note:"
echo "   - .env file contains sensitive credentials"
echo "   - Never commit .env to Git (already in .gitignore)"
echo "   - Keep your App Password secure"
echo ""
echo "📚 For troubleshooting, see: docs/archive/email-guides/EMAIL_SETUP_GUIDE.md"
echo ""
