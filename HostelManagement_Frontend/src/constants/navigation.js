export const ownerNavigation = [
  {
    label: 'Overview',
    to: '/owner/dashboard',
    icon: 'home',
    description: 'Portfolio and performance',
  },
  {
    label: 'Hostels',
    to: '/owner/hostels',
    icon: 'building',
    description: 'Manage your properties',
  },
  {
    label: 'Plans',
    to: '/owner/plans',
    icon: 'document',
    description: 'Manage tenant plans',
  },
  {
    label: 'Agreements',
    to: '/owner/agreements',
    icon: 'clipboard',
    description: 'Manage onboarding flows',
  },
  {
    label: 'Collections',
    to: '/owner/collections',
    icon: 'users',
    description: 'Rent collection & overdue tracking',
  },
  {
    label: 'Other Charges',
    to: '/owner/other-charges',
    icon: 'receipt',
    description: 'Additional charges & billing',
  },
  {
    label: 'Electricity Bills',
    to: '/owner/electricity-bills',
    icon: 'lightning',
    description: 'Electricity bill management',
  },
  {
    label: 'Settlements',
    to: '/owner/settlements',
    icon: 'clipboard',
    description: 'Agreement settlement requests',
  },
  {
    label: 'Extension Requests',
    to: '/owner/extension-requests',
    icon: 'clipboard',
    description: 'Allotment extension requests from tenants',
  },
  {
    label: 'Subscription',
    to: '/owner/subscription',
    icon: 'credit-card',
    description: 'Manage your subscription plan',
  },
  {
    label: 'Support',
    to: '/owner/support',
    icon: 'users',
    description: 'Get help and track requests',
  },
  {
    label: 'Payment Settings',
    to: '/owner/payment-settings',
    icon: 'credit-card',
    description: 'Configure Razorpay account',
  },
  {
    label: 'Reminder Settings',
    to: '/owner/reminder-settings',
    icon: 'bell',
    description: 'SMS reminders & templates',
  },
  {
    label: 'Plan Expiry',
    to: '/owner/plan-expiry-dashboard',
    icon: 'bell',
    description: 'Plan expiry notification dashboard',
  },
  {
    label: 'Notif. Preferences',
    to: '/owner/notification-preferences',
    icon: 'bell',
    description: 'Configure notification settings',
  },
  {
    label: 'Payment History',
    to: '/owner/payment-history',
    icon: 'history',
    description: 'All transactions & receipts',
  },
  {
    label: 'My Profile',
    to: '/owner/profile',
    icon: 'profile',
    description: 'Account details & password',
  },
  {
    label: 'Security',
    to: '/owner/security',
    icon: 'shield-check',
    description: 'MFA & account security',
  },
]

export const tenantNavigation = [
  {
    label: 'My Dashboard',
    to: '/tenant-portal/dashboard',
    icon: 'home',
    description: 'Payment schedule and dues',
  },
  {
    label: 'My Agreements',
    to: '/tenant-portal/agreements',
    icon: 'document',
    description: 'Current, upcoming, and previous agreements',
  },
  {
    label: 'Other Charges',
    to: '/tenant-portal/other-charges',
    icon: 'receipt',
    description: 'Additional charges & payments',
  },
  {
    label: 'Electricity Bills',
    to: '/tenant-portal/electricity-bills',
    icon: 'lightning',
    description: 'Electricity bill payments',
  },
  {
    label: 'Settlements',
    to: '/tenant-portal/settlements',
    icon: 'clipboard',
    description: 'Agreement settlement requests',
  },
  {
    label: 'Notifications',
    to: '/tenant-portal/plan-expiry-notifications',
    icon: 'bell',
    description: 'Plan expiry notifications',
  },
  {
    label: 'Support',
    to: '/tenant-portal/support',
    icon: 'users',
    description: 'Get help and track requests',
  },
  {
    label: 'Payment History',
    to: '/tenant-portal/payment-history',
    icon: 'history',
    description: 'All transactions & receipts',
  },
  {
    label: 'My Profile',
    to: '/tenant-portal/profile',
    icon: 'profile',
    description: 'Account details & password',
  },
  {
    label: 'Security',
    to: '/tenant-portal/security',
    icon: 'shield-check',
    description: 'MFA & account security',
  },
]


export const adminNavigation = [
  // 1. Overview
  {
    label: 'Dashboard',
    to: '/admin/dashboard',
    icon: 'home',
    description: 'System overview & KPIs',
  },

  // 2. Core Management
  {
    label: 'Owners',
    to: '/admin/owners',
    icon: 'users',
    description: 'Manage owner accounts',
  },
  {
    label: 'Users',
    to: '/admin/users',
    icon: 'users',
    description: 'Manage platform accounts',
  },
  {
    label: 'Hostels',
    to: '/admin/hostels',
    icon: 'building',
    description: 'Monitor all hostels',
  },
  {
    label: 'Tenants',
    to: '/admin/tenants',
    icon: 'users',
    description: 'Manage tenant accounts',
  },

  // 3. Subscription Management
  {
    label: 'Subscription Plans',
    to: '/admin/subscription-plans',
    icon: 'credit-card',
    description: 'Create and manage subscription plans',
  },
  {
    label: 'Features',
    to: '/admin/features',
    icon: 'settings',
    description: 'Manage subscription plan features',
  },
  {
    label: 'Owner Subscriptions',
    to: '/admin/owner-subscriptions',
    icon: 'credit-card',
    description: 'View owner plans and lifecycle status',
  },
  {
    label: 'Subscription Activity',
    to: '/admin/subscription-activity',
    icon: 'activity',
    description: 'Review subscription lifecycle events',
  },

  // 4. Financial & Operational Management
  {
    label: 'Payments',
    to: '/admin/payments',
    icon: 'wallet',
    description: 'Payment monitoring & reconciliation',
  },
  {
    label: 'Agreements',
    to: '/admin/agreements',
    icon: 'file-text',
    description: 'Agreement workflow monitoring',
  },
  {
    label: 'Support',
    to: '/admin/support',
    icon: 'headset',
    description: 'Support ticket management',
  },
  {
    label: 'Notifications',
    to: '/admin/notifications',
    icon: 'bell',
    description: 'System notifications & alerts',
  },
  {
    label: 'Notification Management',
    to: '/admin/notification-management',
    icon: 'sliders-horizontal',
    description: 'Channels, policies and templates',
  },

  // 5. Analytics
  {
    label: 'Reports',
    to: '/admin/reports',
    icon: 'chart-no-axes-combined',
    description: 'Platform analytics and business reports',
  },
  {
    label: 'Revenue & Payments',
    to: '/admin/revenue-payments',
    icon: 'chart',
    description: 'Subscription revenue analytics and growth trends',
  },

  // 6. Security & System Administration
  {
    label: 'Audit & Security',
    to: '/admin/audit',
    icon: 'shield-check',
    description: 'Activity logs and security monitoring',
  },
  {
    label: 'System Management',
    to: '/admin/system',
    icon: 'server',
    description: 'Platform health & maintenance',
  },

  // 7. Personal Settings
  {
    label: 'My Profile',
    to: '/admin/profile',
    icon: 'user-round',
    description: 'Account details & password',
  },
  {
    label: 'Security',
    to: '/admin/security',
    icon: 'shield-check',
    description: 'MFA & account security',
  },
  {
    label: 'Settings',
    to: '/admin/settings',
    icon: 'sliders-horizontal',
    description: 'Admin preferences',
  },
];
