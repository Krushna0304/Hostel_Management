# StatCard Component

## Overview
A reusable metric card component for displaying KPI statistics in the admin dashboard.

## Props

| Prop | Type | Required | Description | Example |
|------|------|----------|-------------|---------|
| `title` | string | Yes | Card title/label | "Total Owners" |
| `value` | number/string | Yes | Main metric value | 12 or "75.6%" |
| `description` | string | No | Secondary text | "10 active" |
| `icon` | string | No | Emoji icon | "👥" |
| `trend` | string | No | Trend indicator | "up", "down", "neutral" |

## Usage Examples

### Basic KPI Card
```jsx
<StatCard
  title="Total Owners"
  value={12}
  description="8 active"
  icon="👥"
  trend="up"
/>
```

### With Percentage
```jsx
<StatCard
  title="Occupancy Rate"
  value="75.6%"
  description="189/250 rooms occupied"
  icon="📈"
  trend="up"
/>
```

### Revenue Card
```jsx
<StatCard
  title="Monthly Revenue"
  value="₹4.5L"
  description="This month"
  icon="💰"
  trend="up"
/>
```

### Minimal Card
```jsx
<StatCard
  title="Active Users"
  value={201}
/>
```

## Features

- ✅ Responsive design
- ✅ Hover effects
- ✅ Trend indicators (up/down/neutral)
- ✅ Icon support
- ✅ Clean styling
- ✅ Mobile-friendly

## Styling

Uses Tailwind CSS classes:
- `rounded-lg` - Rounded corners
- `border border-slate-200` - Light border
- `bg-white` - White background
- `shadow-sm` - Subtle shadow
- `hover:shadow-md` - Hover effect
- `transition-shadow` - Smooth transitions

## Color Scheme

**Trends:**
- Up: `text-green-600` (↑)
- Down: `text-red-600` (↓)
- Neutral: `text-slate-600` (→)

## Integration

Used in:
- Admin Dashboard (`Dashboard.jsx`)
- Displays all 8 KPI metrics
- Grid layout with responsive columns

## Example Dashboard Usage

```jsx
import StatCard from '../../components/StatCard'

<div className="grid gap-4 md:grid-cols-2 lg:grid-cols-4">
  <StatCard
    title="Total Owners"
    value={metrics.totalOwners}
    description={`${metrics.activeOwners} active`}
    icon="👥"
    trend="up"
  />
  <StatCard
    title="Total Hostels"
    value={metrics.totalHostels}
    description={`${metrics.totalRooms} rooms`}
    icon="🏠"
    trend="up"
  />
  {/* More cards */}
</div>
```

## File Location
`src/components/StatCard.jsx`

## Dependencies
- React (useEffect, useState, etc.)
- Tailwind CSS

## Browser Support
- Chrome/Edge ✅
- Firefox ✅
- Safari ✅
- Mobile browsers ✅

