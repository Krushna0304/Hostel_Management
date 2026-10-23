# Admin Hostel Management - Quick Start Guide

## Accessing the Module

1. **Login as Admin**
   - Navigate to: `http://localhost:5173/login`
   - Username: `admin` (or your admin account)
   - Role: Select "Admin"
   - Click "Sign in"

2. **Navigate to Hostels**
   - You'll be redirected to admin dashboard
   - Click "Hostels" in the sidebar navigation
   - URL: `http://localhost:5173/admin/hostels`

---

## Features Overview

### 1. List & Search Hostels

**View all hostels in a paginated table:**
- Shows: Hostel Name, Owner, Rooms/Beds, Occupancy %, Tenants, Status, Created Date

**Search:**
- Search by hostel name or owner name (real-time)
- Example: Type "Golden" to find "Golden Plaza Hostel"

**Filter by Status:**
- **Active**: Operating hostels
- **Suspended**: Temporarily disabled hostels
- **Pending Approval**: New hostels awaiting admin approval

**Sort:**
- Date Created (newest first by default)
- Hostel Name (A-Z)
- Occupancy Rate (highest to lowest)

**Pagination:**
- Choose page size: 5, 10, 25, or 50 per page
- Navigate with Previous/Next buttons

---

### 2. View Hostel Details

**Click "View" button on any hostel to see detailed information:**

**Basic Information**
- Owner name and contact number
- Status badge (Active/Suspended/Pending)
- Creation date

**Occupancy Statistics** (Visual cards)
- **Rooms**: Occupied/Total with occupancy %
- **Beds**: Occupied/Total
- **Active Tenants**: Count of current residents
- **Agreements**: Active and settled agreements

**Rooms List**
- Room number and floor
- Room type (e.g., 2-SHARING, 3-SHARING)
- Bed occupancy (occupied/total)

**Active Tenants**
- Tenant name and contact
- Current room
- Check-in date
- Expected check-out date
- Status (ACTIVE, PENDING_SETTLEMENT, etc.)

**Agreements List** (if any)
- Tenant name
- Agreement status (PENDING, APPROVED, SETTLED)
- Start and end dates
- Monthly rent

**Suspension Details** (if suspended)
- Suspension date and time
- Suspension reason

---

### 3. Manage Hostel Status

#### Approve a Hostel (For Pending Hostels)

1. **Find** a hostel with status "PENDING APPROVAL"
2. **Click "View"** or **"Approve"** button in the list
3. **In detail modal**, click **"Approve Hostel"** button
4. **Confirm** in the approval dialog
5. **Success** message appears, hostel status changes to ACTIVE

**When to Approve:**
- After reviewing owner's hostel details
- After verifying hostel infrastructure
- To make hostel visible to tenants

#### Suspend a Hostel

1. **Find** the hostel (typically ACTIVE)
2. **Click "View"** or **"Suspend"** button in the list
3. **In detail modal**, click **"Suspend Hostel"** button
4. **Enter suspension reason** (required):
   - Examples: "Safety violations detected", "Non-compliance with regulations", "Pending inspection"
5. **Click "Suspend"** button
6. **Success** message appears, hostel status changes to SUSPENDED

**When to Suspend:**
- Safety or health violations
- Non-compliance with platform rules
- Pending regulatory inspection
- Owner account issues
- Temporary maintenance

#### Reactivate a Hostel

1. **Find** a suspended hostel
2. **Click "View"** or **"Reactivate"** button in the list
3. **In detail modal**, click **"Reactivate Hostel"** button
4. **Enter reactivation reason** (required):
   - Examples: "Issues resolved", "Inspection passed", "Compliance verified"
5. **Click "Reactivate"** button
6. **Success** message appears, hostel status changes to ACTIVE

**Consequences of Status Changes:**
- **SUSPENDED**: Hostel becomes invisible to tenants, new bookings blocked
- **ACTIVE**: Hostel visible to tenants, accepting bookings
- **PENDING_APPROVAL**: Hostel not yet approved for public listing

---

## Common Workflows

### Workflow 1: Approve a New Hostel

```
1. Admin dashboard → Hostels
2. Filter by Status = "Pending Approval"
3. Click "View" on hostel
4. Review all details (rooms, beds, owner info)
5. Click "Approve Hostel"
6. Confirm in dialog
7. Hostel now ACTIVE and visible to tenants
```

### Workflow 2: Suspend Hostel for Violations

```
1. Admin dashboard → Hostels
2. Search for hostel (if needed)
3. Click "View"
4. Review tenant complaints/issues in detail modal
5. Click "Suspend Hostel"
6. Enter reason (e.g., "Safety violations found during inspection")
7. Notify owner separately about suspension
8. Hostel becomes invisible, tenants cannot book
```

### Workflow 3: Monitor Hostel Occupancy

```
1. Admin dashboard → Hostels
2. View list - see occupancy % for each hostel
3. Click "View" on low-occupancy hostel
4. See occupancy stats, active tenants, rooms
5. Use data for reporting/analysis
```

### Workflow 4: Audit Hostel Status Changes

```
1. Admin dashboard → Hostels
2. View detail modal to see suspension/approval history
3. Check suspended_at, suspension_reason fields
4. Use for compliance auditing
```

---

## Tips & Best Practices

### Searching
- **Search is case-insensitive**: "golden" finds "Golden Plaza"
- **Partial match works**: "Plaza" finds "Golden Plaza Hostel"
- **Owner name search**: Search owner name to find all their hostels

### Filtering
- **Use status filter** to quickly find hostels needing action
- **Sort by occupancy** to identify underperforming properties

### Detail Modal
- **Scroll within modal** to see all information
- **Cards show key metrics** at a glance
- **Tenant list shows active only** (settled tenants excluded)

### Actions
- **Always provide reason** when suspending/reactivating
- **Reasons are logged** for audit trail
- **Actions are instant** but should be reviewed with owner if possible

### Mobile
- Desktop table view automatically switches to card view on mobile
- All functionality available on mobile devices
- Modals are responsive and full-screen on small devices

---

## API Endpoints (For Developers)

All endpoints require Admin JWT token with ADMIN role.

```bash
# List all hostels with filtering
GET /admin/hostels/list?status=ACTIVE&page=0&size=10&sortBy=created_at

# Get hostels by status
GET /admin/hostels/status/SUSPENDED?page=0&size=10

# Get hostel details
GET /admin/hostels/{hostelId}

# Approve hostel
POST /admin/hostels/{hostelId}/approve
Body: { reason?: "Optional reason" }

# Suspend hostel
POST /admin/hostels/{hostelId}/suspend
Body: { reason: "Required suspension reason" }

# Reactivate hostel
POST /admin/hostels/{hostelId}/reactivate
Body: { reason: "Reactivation reason" }

# Health check
GET /admin/hostels/health
```

---

## Troubleshooting

### No Hostels Showing?
- ✅ Check if filters are applied too strictly
- ✅ Try clearing search/status filters
- ✅ Verify you have admin role

### Cannot Find Specific Hostel?
- ✅ Try searching by hostel name or owner name
- ✅ Check status filter isn't hiding it
- ✅ Use browser find (Ctrl+F) on the list

### Action Failed?
- ✅ Check internet connection
- ✅ Verify reason is entered (for suspend/reactivate)
- ✅ Look for error message at top of page
- ✅ Try refreshing and retrying

### Detail Modal Not Loading?
- ✅ Wait a moment (detail loading shown with skeleton)
- ✅ Check console for errors (F12)
- ✅ Try closing and reopening

### Permission Denied?
- ✅ Verify logged in as Admin user
- ✅ Check JWT token is valid
- ✅ Try logging out and logging back in

---

## Important Notes

### Hostel Status Definitions

| Status | Visibility | Booking | Use Case |
|--------|-----------|---------|----------|
| ACTIVE | Visible to tenants | Accepting bookings | Operating normally |
| SUSPENDED | Hidden from tenants | No bookings | Violations, inspection, maintenance |
| PENDING_APPROVAL | Hidden from public | No bookings | New hostel awaiting approval |

### Data Consistency
- Admin views are **read-only** for most data (rooms, tenants, agreements)
- Only **status** can be managed by admin
- Owner retains control of hostel details, room management, etc.
- Changes are **immediate** and visible to all users

### Audit Trail
- All admin actions are logged with timestamp
- Suspension/approval reasons are recorded
- Admin user ID is captured for accountability
- Historical data preserved for compliance

---

## Next Steps

1. **Test the module**: Approve a pending hostel
2. **Monitor occupancy**: Check hostel statistics
3. **Review suspensions**: Regularly check suspended hostels
4. **Export data**: (Future feature) Export hostel report
5. **Set alerts**: (Future feature) Configure low occupancy alerts

---

For more information, see:
- `ADMIN_HOSTEL_MANAGEMENT_IMPLEMENTATION.md` - Technical implementation details
- `ADMIN_ARCHITECTURE.md` - Overall admin dashboard architecture
- `ADMIN_OWNERS_IMPLEMENTATION.md` - Similar owner management module reference


