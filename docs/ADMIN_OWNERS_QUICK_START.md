# Admin Owners Module - Quick Start Guide

**Last Updated**: September 27, 2026

---

## ✅ What's Included

### Pages
- **Owners** - Main list with search, filter, sort, pagination
- **Owner Details** - Full profile modal with statistics
- **Suspend/Reactivate** - Action modals with reason input

### Features
- 🔍 Real-time search by name, email, username
- 🎯 Filter by status (Active, Suspended, Pending)
- 📊 Filter by subscription tier (Free, Standard, Premium, Enterprise)
- 📈 Sort by multiple fields with ascending/descending
- 📄 Configurable pagination (5, 10, 25, 50 per page)
- 👁️ View detailed owner profiles with statistics
- ⏸️ Suspend owners with audit trail
- ▶️ Reactivate suspended owners with audit trail
- 📱 Fully responsive (desktop & mobile)
- ⚡ Real-time validation and error handling

---

## 🚀 Getting Started

### Step 1: Verify Compilation
```bash
# Backend
cd HostelManagment_Backend
mvn clean compile

# Frontend
cd HostelManagement_Frontend
npm run build
```

Both should complete with **Exit Code: 0**

### Step 2: Run Application

**Backend:**
```bash
cd HostelManagment_Backend
mvn spring-boot:run
```
Server runs at: `http://localhost:8080`

**Frontend:**
```bash
cd HostelManagement_Frontend
npm run dev
```
App runs at: `http://localhost:3000`

### Step 3: Access Admin Owners
1. Go to: `http://localhost:3000`
2. Login with admin credentials
3. Navigate to: **Admin → Owners**

---

## 📊 Using the Owners Page

### Search
- Click search box at top
- Type owner name, email, or username
- Results update in real-time

### Filter
- **Status**: All / Active / Suspended / Pending Verification
- **Subscription**: All Tiers / Free / Standard / Premium / Enterprise
- Click dropdown to select

### Sort
- **Sort By**: Created Date, Name, Username, Subscription Tier
- **Order**: Ascending or Descending

### Pagination
- **Page Size**: Select 5, 10, 25, or 50 items per page
- **Navigation**: Use Previous/Next buttons
- Shows current page and total pages

### View Owner Details
1. Click **View** button on any owner row
2. Modal opens with:
   - Basic info (name, email, phone, join date)
   - Subscription details (plan, status, dates)
   - Statistics (hostels, tenants, revenue)
   - Recent activity (if available)
3. Click **Close** to dismiss

### Suspend Owner
1. Click **Suspend** button on active owner
2. Modal appears
3. Enter reason for suspension
4. Click **Suspend** to confirm
5. Owner status changes to SUSPENDED
6. Success message displays

### Reactivate Owner
1. Click **Reactivate** button on suspended owner
2. Modal appears
3. Enter reason for reactivation
4. Click **Reactivate** to confirm
5. Owner status changes to ACTIVE
6. Success message displays

---

## 📱 Mobile Experience

The component is fully responsive:
- **Desktop**: Table view with all columns
- **Tablet**: Adjusted table layout
- **Mobile**: Card-based layout with stacked info

All features work identically on mobile devices.

---

## 🔧 Backend API Endpoints

All endpoints require admin role and JWT token.

### List Owners
```
GET /admin/owners/list?search=&status=&subscriptionTier=&page=0&pageSize=10&sortBy=created_at&sortDir=DESC
```

### Get Owner Details
```
GET /admin/owners/{ownerId}
```

### Suspend Owner
```
POST /admin/owners/{ownerId}/suspend
Body: { "reason": "string" }
```

### Reactivate Owner
```
POST /admin/owners/{ownerId}/reactivate
Body: { "reason": "string" }
```

---

## 🎨 Component Structure

### Frontend Files
```
src/
├── pages/Admin/
│   ├── Owners.jsx (Main component - 400+ lines)
│   └── Owners.css (Styling and animations)
└── services/
    └── adminOwnerService.js (API calls)
```

### Backend Files
```
src/main/java/com/krunity/HostelManagment/
├── dto/AdminOwnerDto.java (Data transfer objects)
├── service/AdminOwnerService.java (Business logic)
├── controller/AdminOwnerController.java (REST endpoints)
└── repository/ (Existing repositories - minor updates)
```

---

## 🔐 Security

- ✅ Admin role required for all endpoints
- ✅ JWT token validation
- ✅ Audit trails for all actions
- ✅ Input validation on both client and server
- ✅ CORS configured for cross-origin requests

---

## 🧪 Testing Scenarios

### Scenario 1: List and Filter Owners
1. Navigate to Owners page
2. Verify all owners are listed
3. Test search - type owner name
4. Test status filter - select different statuses
5. Test subscription filter - select different tiers
6. Test sorting - change sort field and order
7. Test pagination - move between pages

### Scenario 2: View Owner Details
1. Click View on any owner
2. Verify all information displays correctly
3. Check that statistics are populated
4. Verify recent activity shows (if available)
5. Check responsive layout on mobile

### Scenario 3: Suspend Owner
1. Find an ACTIVE owner
2. Click Suspend button
3. Enter a suspension reason
4. Click Suspend to confirm
5. Verify success message
6. Verify owner status changed to SUSPENDED
7. Refresh page - owner should remain SUSPENDED

### Scenario 4: Reactivate Owner
1. Find a SUSPENDED owner
2. Click Reactivate button
3. Enter a reactivation reason
4. Click Reactivate to confirm
5. Verify success message
6. Verify owner status changed to ACTIVE
7. Refresh page - owner should remain ACTIVE

### Scenario 5: Error Handling
1. Try to suspend without entering reason - should be disabled
2. Check error messages display correctly
3. Verify network errors are handled gracefully

---

## 🐛 Common Issues & Solutions

### Issue: "Failed to load owners"
- **Cause**: Backend not running or API error
- **Solution**: Check backend server is running at `http://localhost:8080`

### Issue: "Invalid credentials"
- **Cause**: Not logged in as admin
- **Solution**: Login with admin account and ensure admin role is assigned

### Issue: Modal doesn't open
- **Cause**: Component not fully loaded
- **Solution**: Refresh page, check browser console for errors

### Issue: Suspend button disabled
- **Cause**: Reason field is empty
- **Solution**: Enter a reason first, then click Suspend

### Issue: Changes not persisting
- **Cause**: Frontend state not syncing with backend
- **Solution**: Refresh page to reload data from backend

---

## 📊 API Response Examples

### List Owners Response
```json
{
  "success": true,
  "data": {
    "content": [
      {
        "ownerId": "uuid",
        "name": "John Doe",
        "email": "john@example.com",
        "status": "ACTIVE",
        "subscriptionTier": "PREMIUM",
        "hostelCount": 3,
        "username": "johndoe",
        "createdAt": "2024-01-15T10:30:00"
      }
    ],
    "totalElements": 150,
    "totalPages": 15,
    "number": 0,
    "size": 10
  }
}
```

### Owner Details Response
```json
{
  "success": true,
  "data": {
    "ownerId": "uuid",
    "name": "John Doe",
    "email": "john@example.com",
    "username": "johndoe",
    "phone": "+91-9999999999",
    "status": "ACTIVE",
    "subscriptionTier": "PREMIUM",
    "subscriptionStatus": "ACTIVE",
    "subscriptionStartDate": "2024-01-15T00:00:00",
    "subscriptionEndDate": "2025-01-15T00:00:00",
    "hostelCount": 3,
    "tenantCount": 45,
    "totalRevenue": 500000,
    "createdAt": "2024-01-15T10:30:00",
    "recentActivity": [...]
  }
}
```

---

## 🎯 Key Files Modified/Created

| File | Type | Status | Purpose |
|------|------|--------|---------|
| AdminOwnerDto.java | Backend | NEW | DTOs for owner data |
| AdminOwnerService.java | Backend | NEW | Business logic |
| AdminOwnerController.java | Backend | NEW | REST endpoints |
| RoomAllotmentRepository.java | Backend | FIXED | Removed duplicate method |
| adminOwnerService.js | Frontend | NEW | API service |
| Owners.jsx | Frontend | NEW | Main component (400+ lines) |
| Owners.css | Frontend | NEW | Styling |
| ADMIN_OWNERS_IMPLEMENTATION.md | Doc | NEW | Detailed docs |
| ADMIN_OWNERS_QUICK_START.md | Doc | NEW | This file |

---

## 🚀 Next Steps

1. **Run and test** the module in your local environment
2. **Verify all features** work as expected
3. **Test on mobile** devices for responsiveness
4. **Deploy** to staging/production when ready
5. **Monitor** performance and user feedback

---

## 📞 Quick Reference

- **Backend Compilation**: `mvn clean compile` ✅
- **Frontend Build**: `npm run build` ✅
- **Status**: Ready for testing
- **Breaking Changes**: None
- **Deprecated Features**: None
- **New Dependencies**: None (uses existing libraries)

---

## 📋 Checklist Before Going Live

- [ ] Backend compiled successfully
- [ ] Frontend built successfully
- [ ] Tested list owners functionality
- [ ] Tested search and filters
- [ ] Tested pagination
- [ ] Tested view owner details
- [ ] Tested suspend owner
- [ ] Tested reactivate owner
- [ ] Tested mobile responsiveness
- [ ] Verified error handling
- [ ] Checked security (admin role required)
- [ ] Reviewed audit trails
- [ ] Performance tested (load time, responsiveness)

---

**Ready to use!** 🎉

For more detailed information, see: `ADMIN_OWNERS_IMPLEMENTATION.md`


