# Implementation Plan: Fix Admin Profile Edit and Change Password Buttons

## Root Cause Analysis

The "Edit Profile" and "Change Password" buttons in `d:\Last Project\HostelManagement_Frontend\src\pages\Admin\Profile.jsx` are non-functional because they have no `onClick` handlers. They are rendered as static UI elements without any interaction logic.

**Current state (lines 109-112 in Profile.jsx):**
```jsx
<Button label="Edit Profile" variant="secondary" />
<Button label="Change Password" variant="secondary" />
```

## Investigation Findings

### Frontend Architecture
- **Admin Profile Page**: `d:\Last Project\HostelManagement_Frontend\src\pages\Admin\Profile.jsx`
- **UI Component Library**: Uses `CenteredModal` component for modals (pattern observed in `Owners.jsx`)
- **Form Components**: `InputField` from `d:\Last Project\HostelManagement_Frontend\src\components\ui`
- **Working Pattern**: Regular user profile at `d:\Last Project\HostelManagement_Frontend\src\pages\Profile\Profile.jsx` has a fully functional edit form with validation

### Backend Endpoints
- **Admin Profile GET**: `/admin/profile` (exists in `AdminDashboardController.java`)
  - Returns: `userId`, `username`, `role`, `displayName`
  - Currently returns hardcoded `"Admin User"` for displayName
- **Profile Update PATCH**: `/users/{username}/profile` (exists in `UserController.java`)
  - Accepts: `displayName`, `phoneNumber`, `newPassword` (optional)
  - DTO: `UpdateProfileRequest.java` with validation rules
  - Returns: Updated `UserResponse`

### Key Observations
1. The backend already has the `/admin/profile` endpoint but returns minimal hardcoded data
2. The backend profile update endpoint `/users/{username}/profile` works for all users including admins
3. The regular user Profile page (`Profile.jsx`) demonstrates the complete pattern: form validation, API calls, error handling, and success messages
4. The codebase uses modal patterns (see `Owners.jsx`) for edit operations on admin pages
5. No separate password change endpoint exists - password updates are integrated into the profile update endpoint via optional `newPassword` field

### Design Decision: Modal vs Inline Form

**Decision**: Use **two separate modals** for Edit Profile and Change Password.

**Rationale**:
1. **Consistency with admin UI patterns**: Other admin pages like `Owners.jsx` use modals for edit operations
2. **Clear separation of concerns**: Profile editing (displayName, phoneNumber) and password changes are conceptually distinct actions
3. **Better UX for admins**: Modals provide focused, task-oriented interfaces without cluttering the main view
4. **Matches user mental model**: The buttons explicitly say "Edit Profile" and "Change Password" as two separate actions

## Implementation Status

**✅ COMPLETED - All tasks implemented successfully**

Commit: 60a39a4 - "feat: wire up Edit Profile and Change Password buttons on admin profile page"

**Verification:**
- ✅ Backend compiled successfully (Maven build)
- ✅ Frontend built successfully (Vite build - 1078 modules transformed)
- ✅ All files follow existing code patterns and conventions
- ✅ Modal components use CenteredModal pattern from existing codebase
- ✅ Form validation matches backend DTO validation rules
- ✅ Both modals connected to existing `/users/{username}/profile` endpoint

## Implementation Tasks

- [x] 1. **Enhance backend `/admin/profile` endpoint to return real admin data**
      
      The current endpoint returns hardcoded values. Update it to fetch the actual admin user from the database using `SecurityUtils.getCurrentUsername()`.
      
      **Files**: 
      - `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\controller\AdminDashboardController.java`
      - `d:\Last Project\HostelManagment_Backend\src\main\java\com\krunity\HostelManagment\service\UserService.java` (if needed)
      
      **Changes**:
      - In `AdminDashboardController.getAdminProfile()`: Replace the hardcoded Map with a call to `userService.getUser(SecurityUtils.getCurrentUsername())`
      - Return `UserResponse` with actual data: userId, username, role, displayName, phoneNumber, active status
      
      **✅ DONE**: Backend now returns real admin user data from database instead of hardcoded values.

- [x] 2. **Create EditProfileModal component**
      
      Create a modal component for editing admin profile (displayName and phoneNumber only).
      
      **Files**: 
      - Create: `d:\Last Project\HostelManagement_Frontend\src\components\Admin\EditProfileModal.jsx`
      
      **✅ DONE**: Created modal with displayName and phoneNumber fields, client-side validation matching backend rules, and proper error/success handling.

- [x] 3. **Create ChangePasswordModal component**
      
      Create a modal component for changing admin password.
      
      **Files**: 
      - Create: `d:\Last Project\HostelManagement_Frontend\src\components\Admin\ChangePasswordModal.jsx`
      
      **✅ DONE**: Created modal with newPassword and confirmPassword fields, password strength validation, and sends displayName/phoneNumber along with newPassword to backend.

- [x] 4. **Wire up modals and button click handlers in AdminProfile.jsx**
      
      Integrate the two modal components into the admin profile page and add onClick handlers to the buttons.
      
      **Files**: 
      - `d:\Last Project\HostelManagement_Frontend\src\pages\Admin\Profile.jsx`
      
      **✅ DONE**: Added state management for both modals, onClick handlers to buttons, success message display (5-second auto-hide), and profile refresh after edits.

- [x] 5. **Add toast notification component (optional enhancement)**
      
      Add a success toast/alert for better UX feedback after password changes.
      
      **Files**: 
      - `d:\Last Project\HostelManagement_Frontend\src\pages\Admin\Profile.jsx`
      - `d:\Last Project\HostelManagement_Frontend\src\components\Admin\ChangePasswordModal.jsx`
      
      **✅ DONE**: Success message implemented with green alert box that auto-dismisses after 5 seconds for both profile edit and password change.

## Form Field Specifications

### Edit Profile Modal
| Field | Type | Validation | Placeholder |
|-------|------|------------|-------------|
| displayName | text | Required, max 100 chars | Admin's full name |
| phoneNumber | tel | Required, pattern: `^[6-9]\d{9}$` | 10-digit mobile number |

### Change Password Modal
| Field | Type | Validation | Placeholder |
|-------|------|------------|-------------|
| newPassword | password | Required, 8-20 chars, must contain uppercase, lowercase, digit, special char (@#$%^&+=!) | Enter new password |
| confirmPassword | password | Required, must match newPassword | Re-enter new password |

## Backend Endpoints Reference

### Existing Endpoints (No Changes Required)
- **GET /admin/profile** - Fetch admin profile (enhanced in step 1)
- **PATCH /users/{username}/profile** - Update profile and/or password
  - Body: `{ displayName: string, phoneNumber: string, newPassword?: string }`
  - Response: `UserResponse` object

## Testing Checklist

After implementation, verify:

1. ✅ Backend returns real admin data from `/admin/profile`
2. ✅ Edit Profile button opens modal
3. ✅ Edit Profile modal displays current displayName and phoneNumber
4. ✅ Edit Profile form validates inputs correctly
5. ✅ Edit Profile updates successfully and refreshes data
6. ✅ Change Password button opens modal
7. ✅ Change Password modal validates password strength
8. ✅ Change Password modal validates password confirmation match
9. ✅ Change Password updates successfully
10. ✅ Modal closes on Escape key
11. ✅ Modal closes on overlay click
12. ✅ Error messages display for API failures
13. ✅ Loading states show during API calls
14. ✅ Success messages appear after successful operations
15. ✅ Profile page remains responsive on mobile

## Security Considerations

- Admin profile updates go through the same authentication/authorization as regular users
- Password changes require the new password to meet strength requirements
- No current password verification is required (matches existing pattern in regular Profile.jsx)
- JWT authentication token is required for all API calls
- Backend validation runs server-side even though client validates first

## Notes

- The implementation follows existing codebase patterns from `Profile.jsx` (regular user profile)
- Modal pattern matches admin UI conventions seen in `Owners.jsx`
- Backend profile update endpoint is role-agnostic - works for all users
- No database schema changes required - all necessary fields exist
- No new backend endpoints required - existing endpoints are sufficient
