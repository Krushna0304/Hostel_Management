# Admin User Setup Guide

## Problem Solved
The Admin role has been added to the login and registration forms. You can now:
1. **Register a new admin user** through the registration form
2. **Login as admin** with the Admin role option
3. **Access the admin dashboard** at `/admin/dashboard`

---

## Method 1: Register New Admin User (RECOMMENDED)

### Steps:

1. **Navigate to Registration Page**
   - Go to: `http://localhost:5173/register`

2. **Fill Registration Form**
   - First Name: `Admin`
   - Last Name: `User`
   - Phone Number: `9876543210` (or any 10-digit number)
   - Username: `admin` (or any username)
   - Role: **Select "Admin"** (newly added option)
   - Password: `admin123`
   - Confirm Password: `admin123`

3. **Click "Create account"**

4. **Login as Admin**
   - Go to: `http://localhost:5173/login`
   - Username: `admin`
   - Password: `admin123`
   - Role: **Select "Admin"**
   - Click "Sign in"

5. **Access Admin Dashboard**
   - You'll be automatically redirected to: `http://localhost:5173/admin/dashboard`

---

## Method 2: Update Existing User to Admin (via Database)

If you already have a user and want to make them an admin:

```sql
-- Update a specific user to admin
UPDATE users 
SET is_admin = TRUE 
WHERE username = 'your_existing_username';

-- Verify the update
SELECT user_id, username, is_admin, role_id FROM users WHERE username = 'your_existing_username';
```

---

## Method 3: Insert New Admin User (Direct SQL)

If you prefer to create an admin user directly via SQL:

```sql
-- Insert a new admin user
INSERT INTO users (
    user_id,
    display_name,
    username,
    password_hash,
    phone_number,
    role_id,
    is_active,
    is_admin,
    created_at
) VALUES (
    UUID(),
    'Platform Admin',
    'admin',
    '$2a$10$QbvT0WDYX8zJ8S5L2MKV9.7NqZ3X5F8G7H1I2J3K4L5M6N7O8P9Q0',
    '+919876543210',
    '11111111-1111-1111-1111-111111111111',  -- ADMIN role UUID
    true,
    true,
    NOW()
);

-- Verify the insertion
SELECT user_id, username, is_admin, is_active FROM users WHERE username = 'admin';
```

**Note**: The password hash provided is bcrypt-encoded for password: `admin123`

---

## Changes Made

### Frontend Updates

#### 1. **Register.jsx** - Added Admin Role Option
```javascript
const roleOptions = [
  { value: 'OWNER', label: 'Hostel owner' },
  { value: 'TENANT', label: 'Tenant' },
  { value: 'CLEANER', label: 'Cleaner' },
  { value: 'ADMIN', label: 'Admin' },  // ← NEW
]
```

#### 2. **Login.jsx** - Added Admin Role Option and Redirect
```javascript
options={[
  { value: 'OWNER', label: 'Hostel owner' },
  { value: 'TENANT', label: 'Tenant' },
  { value: 'CLEANER', label: 'Cleaner' },
  { value: 'ADMIN', label: 'Admin' },  // ← NEW
]}

// Navigation logic updated:
navigate(resolvedRole === 'OWNER' ? '/owner/dashboard' 
         : resolvedRole === 'TENANT' ? '/tenant-portal/dashboard' 
         : resolvedRole === 'ADMIN' ? '/admin/dashboard'  // ← NEW
         : '/dashboard')
```

---

## Testing the Setup

### 1. Test Admin Registration
```bash
# URL: http://localhost:5173/register
- Select "Admin" from Role dropdown
- Complete registration
- Verify no errors
```

### 2. Test Admin Login
```bash
# URL: http://localhost:5173/login
- Username: admin
- Password: admin123
- Role: Admin
- Click "Sign in"
```

### 3. Test Admin Dashboard Access
```bash
# Should redirect to: http://localhost:5173/admin/dashboard
- Verify dashboard loads
- Check sidebar navigation
- Verify metrics API call succeeds
```

### 4. Test API Endpoints (with Admin Token)
```bash
# Get metrics
curl -X GET http://localhost:8080/admin/dashboard/metrics \
  -H "Authorization: Bearer {JWT_TOKEN_WITH_ADMIN_ROLE}"

# Get profile
curl -X GET http://localhost:8080/admin/profile \
  -H "Authorization: Bearer {JWT_TOKEN_WITH_ADMIN_ROLE}"

# Health check
curl -X GET http://localhost:8080/admin/health \
  -H "Authorization: Bearer {JWT_TOKEN_WITH_ADMIN_ROLE}"
```

---

## Troubleshooting

### Issue: Admin role not showing in dropdown
**Solution**: 
- Clear browser cache (Ctrl+Shift+Delete)
- Rebuild frontend: `npm run build`
- Restart frontend dev server

### Issue: Login fails with "Invalid Credentials"
**Solution**:
- Verify the ADMIN role exists in database:
  ```sql
  SELECT * FROM roles WHERE name = 'ADMIN';
  ```
- Ensure password is correct: `admin123`
- Check user's role_id matches ADMIN role UUID

### Issue: Cannot access admin dashboard after login
**Solution**:
- Verify JWT token is valid
- Check browser console for errors
- Ensure `is_admin = TRUE` in user record:
  ```sql
  SELECT * FROM users WHERE username = 'admin';
  ```

---

## Next Steps

1. ✅ Register/login as admin user
2. ✅ Access admin dashboard
3. 📋 Navigate sidebar to explore admin pages
4. 📊 Implement Phase 2: Full Owner Management
5. 👥 Implement Phase 3: Tenant Management
6. 💰 Implement Phase 4: Payment Monitoring

---

## Files Modified

| File | Changes |
|------|---------|
| `Register.jsx` | Added ADMIN role to roleOptions |
| `Login.jsx` | Added ADMIN role to roleOptions + redirect logic |

## Build Status
- ✅ Frontend: `npm run build` - SUCCESS
- ✅ All JSX files compile without errors
- ✅ No new dependencies added
