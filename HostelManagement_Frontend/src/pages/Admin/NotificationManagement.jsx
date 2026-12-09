import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import Swal from 'sweetalert2'
import notificationManagementService from '../../services/notificationManagementService'
import { Alert, Badge, Button, CenteredModal, PageHeader, SelectField, Skeleton } from '../../components/ui'

const MODES = ['SINGLE_CHANNEL', 'BOTH', 'PRIMARY_WITH_FALLBACK']
const CHANNELS = {
  SMS: { title: 'SMS templates', subtitle: 'DLT-controlled delivery' },
  WHATSAPP: { title: 'WhatsApp templates', subtitle: 'Meta-approved delivery' },
  EMAIL: { title: 'Email templates', subtitle: 'SMTP delivery' },
}

const label = (value) => value?.replaceAll('_', ' ') || '—'
const wrapLongPreviewWords = (text) => text.replace(/{{[^}]+}}|\S+/g, (word) => {
  if (word.startsWith('{{')) return word
  const characters = Array.from(word)
  return characters.reduce((wrapped, character, index) => (
    wrapped + character + ((index + 1) % 12 === 0 && index < characters.length - 1 ? '\u00ad' : '')
  ), '')
})
const variableNames = (body) => [
  ...new Set(
    [
      ...[...body.matchAll(/\{([a-zA-Z][a-zA-Z0-9_]*)}/g)].map((match) => match[1]),
      ...[...body.matchAll(/\{{2,3}\s*(\d+)\s*\}{2,3}/g)].map((match) => `var${match[1]}`),
    ],
  ),
]
const numberedVariables = (body) =>
  [...body.matchAll(/\{{2,3}\s*(\d+)\s*\}{2,3}/g)].map((match) => Number(match[1]))
const validateVariableType = (body, variableType) => {
  const numbers = numberedVariables(body)
  const names = [...body.matchAll(/\{([a-zA-Z][a-zA-Z0-9_]*)}/g)].map((match) => match[1])
  if (variableType === 'NUMBER') {
    if (names.length) return 'Number type requires numbered placeholders such as {{1}}.'
    const distinctNumbers = [...new Set(numbers)]
    if (distinctNumbers.some((number, index) => number !== index + 1)) {
      return 'Numbered placeholders must start at {{1}} and appear in order without gaps.'
    }
  } else if (numbers.length) {
    return 'Name type requires named placeholders such as {tenantName}; numbered placeholders are not allowed.'
  }
  return ''
}
const bodyFor = (eventType) => eventType === 'OTHER_CHARGE_CREATED'
  ? 'Dear {tenantName}, a charge of ₹{amount} for {chargeName} has been added to your account.'
  : 'Dear {tenantName}, your agreement for {hostelRoom} has been created. Activate it here: {activationUrl}'

const blank = (channel, notificationType = 'AGREEMENT_CREATED') => {
  const body = bodyFor(notificationType)
  return {
    templateKey: '', notificationType, channel, locale: 'en', version: 1, variableType: 'NAME',
    approvalStatus: 'DRAFT', body,
    providerTemplateId: '', dltEntityId: '', dltHeaderId: '', providerCategory: 'UTILITY',
    headerText: '', headerExample: '', footerText: '', bodyExamplesJson: '{}', buttonsJson: '',
  }
}

const statusVariant = (status) => ({
  DRAFT: 'neutral',
  PENDING_APPROVAL: 'warning',
  APPROVED: 'success',
  REJECTED: 'danger',
  NOT_PRESENT: 'neutral',
  ARCHIVED: 'neutral',
}[status] || 'neutral')

const parseButtons = (source) => {
  if (!source) return []
  try {
    const parsed = JSON.parse(source)
    return Array.isArray(parsed) ? parsed : []
  } catch {
    return []
  }
}

const parseObject = (source) => {
  if (!source) return {}
  try {
    const parsed = JSON.parse(source)
    return parsed && typeof parsed === 'object' && !Array.isArray(parsed) ? parsed : {}
  } catch {
    return {}
  }
}

const parseStringList = (source) => {
  if (!source) return []
  try {
    const parsed = JSON.parse(source)
    return Array.isArray(parsed) ? parsed.map(String) : [source]
  } catch {
    return [source]
  }
}

const previewBody = (body, variableType) => body
  .replace(/\{var(\d+)}/g, (_match, number) => `{{${variableType === 'NUMBER' ? number : `var${number}`}}}`)
  .replace(/\{([a-zA-Z][a-zA-Z0-9_]*)}/g, (_match, name) => `{{${name}}}`)

const fillTestBody = (body, values, variableType) => body
  .replace(/\{([a-zA-Z][a-zA-Z0-9_]*)}/g, (_match, name) => {
    const placeholder = variableType === 'NUMBER' && /^var\d+$/.test(name)
      ? `{{${name.slice(3)}}}`
      : `{{${name}}}`
    return values[name]?.trim() || placeholder
  })

const formatDateTime = (value) => (value ? new Date(value).toLocaleString() : '—')
const username = (actor) => {
  if (!actor) return '—'
  if (typeof actor === 'string') {
    // Older records can contain a Java User object's default toString() value.
    // That value has no username, so avoid exposing it as an audit value.
    return /(?:^|\.)User@[\da-f]+$/i.test(actor) ? '—' : actor
  }
  return actor.username || actor.userName || '—'
}
const wait = (milliseconds) => new Promise((resolve) => setTimeout(resolve, milliseconds))

const insertVariable = (body, name) => `${body || ''}${body?.trim() ? ' ' : ''}{${name}}`

function Lifecycle({ channel }) {
  const steps = channel === 'SMS'
    ? ['Register DLT content', 'Link MSG91 Flow', 'Validate fields', 'Production test', 'Activate version']
    : channel === 'WHATSAPP'
      ? ['Submit to MSG91/Meta', 'Provider approval', 'Validate content', 'Production test', 'Activate version']
      : ['Create SMTP template', 'Validate variables', 'Production test', 'Activate version']
  return (
    <ol className="grid gap-3 md:grid-cols-5">
      {steps.map((step, index) => (
        <li className="rounded-xl border border-slate-200 bg-white p-3" key={step}>
          <span className="mb-3 flex h-6 w-6 items-center justify-center rounded-full bg-slate-900 text-xs font-bold text-white">{index + 1}</span>
          <p className="text-sm font-semibold text-slate-800">{step}</p>
        </li>
      ))}
    </ol>
  )
}

export default function NotificationManagement() {
  const [activeChannel, setActiveChannel] = useState('SMS')
  const [activeSection, setActiveSection] = useState('SMS')
  const [events, setEvents] = useState([])
  const [eventName, setEventName] = useState('')
  const [showAddEvent, setShowAddEvent] = useState(false)
  const [showPolicyForm, setShowPolicyForm] = useState(false)
  const [settings, setSettings] = useState(null)
  const [policies, setPolicies] = useState([])
  const [templates, setTemplates] = useState([])
  const [outbox, setOutbox] = useState(null)
  const [providerStatus, setProviderStatus] = useState(null)
  const [forms, setForms] = useState({
    SMS: blank('SMS'),
    WHATSAPP: blank('WHATSAPP'),
    EMAIL: blank('EMAIL'),
  })
  const [policy, setPolicy] = useState({
    notificationType: 'AGREEMENT_CREATED',
    channel: 'SMS',
    templateKey: '',
    enabled: false,
    deliveryMode: 'SINGLE_CHANNEL',
    priority: 1,
    maxAttempts: 3,
  })
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [syncingTemplateId, setSyncingTemplateId] = useState(null)
  const [syncingAllTemplates, setSyncingAllTemplates] = useState(false)
  const [syncingWithProvider, setSyncingWithProvider] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [showCreate, setShowCreate] = useState(false)
  const [showButtonMenu, setShowButtonMenu] = useState(false)
  const [selectedTemplate, setSelectedTemplate] = useState(null)
  const [testingTemplate, setTestingTemplate] = useState(null)
  const [testRecipientPhone, setTestRecipientPhone] = useState('')
  const [testVariables, setTestVariables] = useState({})
  const [sendingTest, setSendingTest] = useState(false)
  const [mappingEvent, setMappingEvent] = useState('')
  const [openActionMenuId, setOpenActionMenuId] = useState(null)
  const buttonMenuRef = useRef(null)
  const actionMenuRef = useRef(null)

  const load = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      const [eventResult, settingsResult, policyResult, templateResult, outboxResult, providerStatusResult] =
        await Promise.all([
          notificationManagementService.getEvents(),
          notificationManagementService.getSettings(),
          notificationManagementService.getPolicies(),
          notificationManagementService.getTemplates(),
          notificationManagementService.getOutboxSummary(),
          notificationManagementService.getProviderStatus(),
        ])
      const loadedEvents = eventResult.data
      const activeEventNames = new Set(loadedEvents.filter((item) => item.active).map((item) => item.eventName))
      const defaultEvent = loadedEvents.find((item) => item.active)?.eventName || ''
      setEvents(loadedEvents)
      setForms((currentForms) => Object.fromEntries(Object.entries(currentForms).map(([channel, form]) => (
        [channel, activeEventNames.has(form.notificationType)
          ? form
          : blank(channel, defaultEvent)]
      ))))
      setPolicy((currentPolicy) => activeEventNames.has(currentPolicy.notificationType)
        ? currentPolicy
        : { ...currentPolicy, notificationType: defaultEvent, templateKey: '' })
      setSettings({ emailEnabled: false, ...settingsResult.data })
      setPolicies(policyResult.data)
      setTemplates(templateResult.data)
      setOutbox(outboxResult.data)
      setProviderStatus(providerStatusResult.data)
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to load notification management.')
    } finally {
      setLoading(false)
    }
  }, [])

  const refreshTemplateTable = async () => {
    const result = await notificationManagementService.getTemplates()
    setTemplates(result.data)
    setSelectedTemplate((currentTemplate) => currentTemplate
      ? result.data.find((item) => item.templateId === currentTemplate.templateId) || currentTemplate
      : currentTemplate)
  }

  useEffect(() => { load() }, [load])

  useEffect(() => {
    if (!showButtonMenu) return undefined
    const closeMenu = (event) => {
      if (!buttonMenuRef.current?.contains(event.target)) setShowButtonMenu(false)
    }
    document.addEventListener('pointerdown', closeMenu)
    return () => document.removeEventListener('pointerdown', closeMenu)
  }, [showButtonMenu])

  useEffect(() => {
    if (!openActionMenuId) return undefined
    const closeMenu = (event) => {
      if (!actionMenuRef.current?.contains(event.target)) setOpenActionMenuId(null)
    }
    const closeOnEscape = (event) => {
      if (event.key === 'Escape') setOpenActionMenuId(null)
    }
    document.addEventListener('pointerdown', closeMenu)
    document.addEventListener('keydown', closeOnEscape)
    return () => {
      document.removeEventListener('pointerdown', closeMenu)
      document.removeEventListener('keydown', closeOnEscape)
    }
  }, [openActionMenuId])

  const template = forms[activeChannel]
  const variables = variableNames(template.body)
  const variableTypeError = activeChannel === 'WHATSAPP'
    ? validateVariableType(template.body, template.variableType)
    : ''
  const templateButtons = parseButtons(template.buttonsJson)
  const quickReplyCount = templateButtons.filter((button) => button.type === 'QUICK_REPLY').length
  const phoneButtonCount = templateButtons.filter((button) => button.type === 'PHONE_NUMBER').length
  const websiteButtonCount = templateButtons.filter((button) => button.type === 'URL').length
  const channelTemplates = useMemo(
    () => templates.filter((item) => item.channel === activeChannel),
    [templates, activeChannel],
  )
  const policyTemplateOptions = useMemo(() => [...new Set(templates
    .filter((item) => item.notificationType === policy.notificationType
      && item.channel === policy.channel)
    .map((item) => item.templateKey))]
    .map((templateKey) => ({ value: templateKey, label: templateKey })),
  [templates, policy.notificationType, policy.channel])
  const eventOptions = useMemo(() => events
    .filter((item) => item.active)
    .map((item) => ({ value: item.eventName, label: label(item.eventName) })),
  [events])

  const updateTemplate = (changes) =>
    setForms((all) => ({ ...all, [activeChannel]: { ...all[activeChannel], ...changes } }))

  const chooseEvent = (notificationType) => {
    const body = bodyFor(notificationType)
    updateTemplate({
      notificationType,
      body,
      variableType: 'NAME',
    })
  }

  const updateBody = (body) =>
    updateTemplate({ body })

  const createTemplate = async (event) => {
    event.preventDefault()
    setSaving(true)
    setError('')
    setNotice('')
    try {
      await notificationManagementService.createTemplate({
        ...template,
        approvalStatus: 'DRAFT',
        version: Number(template.version),
      })
      setForms((all) => ({ ...all, [activeChannel]: blank(activeChannel) }))
      setShowCreate(false)
      setNotice(activeChannel === 'WHATSAPP'
        ? 'WhatsApp template submitted to MSG91. It remains pending provider approval.'
        : `${activeChannel} draft created.`)
      await load()
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to create the template.')
    } finally {
      setSaving(false)
    }
  }

  const saveSettings = async () => {
    setSaving(true)
    setError('')
    try {
      const result = await notificationManagementService.updateSettings(settings)
      setSettings(result.data)
      setNotice('Channel settings saved.')
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to save channel settings.')
    } finally {
      setSaving(false)
    }
  }

  const createEvent = async (event) => {
    event.preventDefault()
    setSaving(true)
    setError('')
    setNotice('')
    try {
      const result = await notificationManagementService.createEvent({ eventName })
      const createdEvent = result.data
      setEvents((currentEvents) => [...currentEvents, createdEvent]
        .sort((left, right) => left.eventName.localeCompare(right.eventName)))
      setEventName('')
      setShowAddEvent(false)
      setNotice(`Event ${createdEvent.eventName} added.`)
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to add the event.')
    } finally {
      setSaving(false)
    }
  }

  const savePolicy = async (event) => {
    event.preventDefault()
    setSaving(true)
    setError('')
    try {
      await notificationManagementService.savePolicy({
        ...policy,
        priority: Number(policy.priority),
        maxAttempts: Number(policy.maxAttempts),
      })
      setShowPolicyForm(false)
      setNotice('Delivery policy saved.')
      await load()
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to save the delivery policy.')
    } finally {
      setSaving(false)
    }
  }

  const openNewPolicyForm = () => {
    setPolicy({
      notificationType: events.find((item) => item.active)?.eventName || '',
      channel: 'SMS',
      templateKey: '',
      enabled: false,
      deliveryMode: 'SINGLE_CHANNEL',
      priority: 1,
      maxAttempts: 3,
    })
    setShowPolicyForm(true)
  }

  const openEditPolicyForm = (item) => {
    setPolicy({
      notificationType: item.notificationType,
      channel: item.channel,
      templateKey: item.templateKey || '',
      enabled: item.enabled,
      deliveryMode: item.deliveryMode,
      priority: item.priority,
      maxAttempts: item.maxAttempts,
    })
    setShowPolicyForm(true)
  }

  const assignTemplateEvent = async () => {
    if (!selectedTemplate || !mappingEvent.trim()) return
    setSaving(true)
    setError('')
    setNotice('')
    try {
      const result = await notificationManagementService.assignTemplateEvent(
        selectedTemplate.templateId,
        mappingEvent.trim(),
      )
      setTemplates((currentTemplates) => currentTemplates.map((item) =>
        item.templateId === result.data.templateId ? result.data : item))
      setSelectedTemplate(result.data)
      setNotice(`Template mapped to ${result.data.notificationType}. Select its key in the delivery policy to enable routing.`)
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to map the imported template.')
    } finally {
      setSaving(false)
    }
  }

  const syncTemplate = async (templateId) => {
    setSyncingTemplateId(templateId)
    setError('')
    setNotice('')
    try {
      const result = await notificationManagementService.syncTemplate(templateId)
      const updatedTemplate = result.data
      setTemplates((currentTemplates) => currentTemplates.map((item) =>
        item.templateId === templateId ? updatedTemplate : item))
      setSelectedTemplate((currentTemplate) =>
        currentTemplate?.templateId === templateId ? updatedTemplate : currentTemplate)
      setNotice(`Provider status: ${updatedTemplate?.providerStatus || updatedTemplate?.approvalStatus || 'unknown'}`)
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to synchronize provider status.')
    } finally {
      setSyncingTemplateId(null)
    }
  }

  const syncAllTemplates = async () => {
    setSyncingAllTemplates(true)
    setError('')
    setNotice('')
    try {
      const result = await notificationManagementService.syncAllTemplates()
      setNotice(`Synced ${result.data?.synchronized || 0} of ${result.data?.total || 0} WhatsApp templates.`)
      try {
        await refreshTemplateTable()
      } catch (refreshError) {
        setError(refreshError.response?.data?.message || 'Templates were synchronized, but the table could not be refreshed.')
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to synchronize WhatsApp templates.')
    } finally {
      setSyncingAllTemplates(false)
    }
  }

  const syncTemplatesWithProvider = async () => {
    setSyncingWithProvider(true)
    setError('')
    setNotice('')
    try {
      const result = await notificationManagementService.syncTemplatesWithProvider()
      const { imported = 0, updated = 0, markedNotPresent = 0, skippedMissingBody = 0 } = result.data || {}
      setNotice(`Provider sync complete: ${imported} imported, ${updated} updated, ${markedNotPresent} marked not present.${skippedMissingBody ? ` ${skippedMissingBody} provider template(s) could not be imported because MSG91 did not return the template content.` : ''}`)
      try {
        await refreshTemplateTable()
      } catch (refreshError) {
        setError(refreshError.response?.data?.message || 'Provider sync completed, but the table could not be refreshed.')
      }
    } catch (err) {
      setError(err.response?.data?.message || 'Unable to synchronize templates with MSG91.')
    } finally {
      setSyncingWithProvider(false)
    }
  }

  const openTemplateTest = (item) => {
    setOpenActionMenuId(null)
    setTestRecipientPhone('')
    setTestVariables(Object.fromEntries(variableNames(item.body || '').map((name) => [name, ''])))
    setTestingTemplate(item)
  }

  const submitTemplateTest = async (event) => {
    event.preventDefault()
    if (!testingTemplate) return
    setSendingTest(true)
    try {
      const started = await notificationManagementService.testTemplate(testingTemplate.templateId, {
        recipientPhone: testRecipientPhone,
        variables: testVariables,
      })
      const testId = started.data.testId
      for (let attempt = 0; attempt < 60; attempt += 1) {
        const statusResponse = await notificationManagementService.getTemplateTestStatus(testId)
        const { status, failureReason } = statusResponse.data
        if (status === 'DELIVERED') {
          setTestingTemplate(null)
          await Swal.fire({
            icon: 'success',
            title: 'Message delivered',
            text: `The test message was delivered to ${testRecipientPhone}.`,
          })
          return
        }
        if (status === 'FAILED') {
          setTestingTemplate(null)
          await Swal.fire({
            icon: 'error',
            title: 'Message not delivered',
            text: failureReason || 'MSG91 reported that the test message failed.',
          })
          return
        }
        if (attempt < 59) await wait(2000)
      }
      setTestingTemplate(null)
      await Swal.fire({
        icon: 'warning',
        title: 'Delivery not confirmed',
        text: 'MSG91 has not confirmed delivery yet. No success status was recorded.',
      })
    } catch (err) {
      setTestingTemplate(null)
      await Swal.fire({
        icon: 'error',
        title: 'Test message failed',
        text: err.response?.data?.message || 'Unable to send or verify the test message.',
      })
    } finally {
      setSendingTest(false)
    }
  }

  if (loading) return <Skeleton className="h-96" />
  const config = CHANNELS[activeChannel]

  return (
    <div className="space-y-6">
      <PageHeader
        eyebrow="Operations / Notifications"
        title="Notification template control"
        description="Manage versioned SMS, WhatsApp and email templates."
      />
      {error && <Alert type="error">{error}</Alert>}
      {notice && <Alert type="success">{notice}</Alert>}

      <section className="grid gap-3 sm:grid-cols-2 xl:grid-cols-5">
        {[['Queued', outbox?.pending], ['Processing', outbox?.processing], ['Submitted', outbox?.submitted], ['Delivered', outbox?.delivered], ['Failed', outbox?.failed]].map(([title, value]) => (
          <div key={title} className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
            <p className="text-xs font-semibold uppercase tracking-wide text-slate-500">{title}</p>
            <p className="mt-2 text-2xl font-bold text-slate-950">{Number(value || 0).toLocaleString('en-IN')}</p>
          </div>
        ))}
      </section>

      <section className="rounded-3xl border border-slate-200 bg-white p-5 shadow-sm">
        <div className="flex flex-wrap items-end justify-between gap-4">
          <div>
            <h2 className="font-semibold text-slate-950">Channel readiness</h2>
            <p className="mt-1 text-sm text-slate-500">A disabled channel cannot be queued.</p>
          </div>
          <Button label={saving ? 'Saving…' : 'Save channel settings'} disabled={saving} onClick={saveSettings} />
        </div>
        <div className="mt-4 grid gap-4 md:grid-cols-3">
          <label className="flex min-h-14 items-center gap-3 rounded-xl border border-slate-200 px-4 text-sm font-semibold">
            <input type="checkbox" checked={!!settings?.smsEnabled} onChange={(event) => setSettings({ ...settings, smsEnabled: event.target.checked })} /> SMS delivery enabled
          </label>
          <label className="flex min-h-14 items-center gap-3 rounded-xl border border-slate-200 px-4 text-sm font-semibold">
            <input type="checkbox" checked={!!settings?.whatsappEnabled} onChange={(event) => setSettings({ ...settings, whatsappEnabled: event.target.checked })} /> WhatsApp delivery enabled
          </label>
          <label className="flex min-h-14 items-center gap-3 rounded-xl border border-slate-200 px-4 text-sm font-semibold">
            <input type="checkbox" checked={!!settings?.emailEnabled} onChange={(event) => setSettings({ ...settings, emailEnabled: event.target.checked })} /> Email delivery enabled
          </label>
        </div>
      </section>

      <section className="overflow-hidden rounded-3xl border border-slate-200 bg-white shadow-sm">
        <div className="border-b border-slate-200 px-5 pt-5">
          <div className="flex flex-wrap gap-2" role="tablist">
            {[
              ...Object.keys(CHANNELS).map((channel) => ({ key: channel, title: CHANNELS[channel].title })),
              { key: 'EVENTS', title: 'Events' },
              { key: 'POLICY', title: 'Delivery policy' },
            ].map((tab) => (
              <button
                key={tab.key}
                type="button"
                role="tab"
                aria-selected={activeSection === tab.key}
                onClick={() => {
                  setActiveSection(tab.key)
                  if (CHANNELS[tab.key]) setActiveChannel(tab.key)
                }}
                className={`rounded-t-xl px-5 py-3 text-sm font-semibold transition ${activeSection === tab.key ? 'bg-slate-900 text-white' : 'bg-slate-100 text-slate-600 hover:bg-slate-200'}`}
              >
                {tab.title}
              </button>
            ))}
          </div>
        </div>

        {activeSection === 'EVENTS' && (
          <div className="p-5">
            <div className="flex flex-wrap items-end justify-between gap-4">
              <div>
                <h2 className="font-semibold text-slate-950">Events</h2>
                <p className="mt-1 text-sm text-slate-500">Manage notification events used by templates and delivery policies.</p>
              </div>
              <Button label="Add event" onClick={() => {
                setEventName('')
                setShowAddEvent(true)
              }} />
            </div>
            <div className="mt-4 overflow-x-auto rounded-2xl border border-slate-200">
              <table className="w-full min-w-[640px] text-left text-sm">
                <thead className="border-b bg-slate-50 text-slate-600">
                  <tr>
                    <th className="px-4 py-3">Event name</th>
                    <th>Status</th>
                    <th>Created by</th>
                    <th>Created at</th>
                    <th>Updated by</th>
                    <th>Updated at</th>
                  </tr>
                </thead>
                <tbody>
                  {events.length ? events.map((item) => (
                    <tr className="border-b last:border-b-0" key={item.eventId}>
                      <td className="px-4 py-3 font-semibold text-slate-900">{label(item.eventName)}</td>
                      <td><Badge variant={item.active ? 'success' : 'neutral'}>{item.active ? 'Active' : 'Inactive'}</Badge></td>
                      <td>{username(item.createdBy)}</td>
                      <td>{formatDateTime(item.createdAt)}</td>
                      <td>{username(item.updatedBy)}</td>
                      <td>{formatDateTime(item.updatedAt)}</td>
                    </tr>
                  )) : (
                    <tr><td colSpan="6" className="px-4 py-8 text-center text-slate-500">No events found. Add an event to use it in a policy or template.</td></tr>
                  )}
                </tbody>
              </table>
            </div>
          </div>
        )}

        {activeSection === 'POLICY' && (
          <div className="p-5">
            <div className="flex flex-wrap items-end justify-between gap-4">
              <div>
                <h2 className="font-semibold text-slate-950">Delivery policy</h2>
                <p className="mt-1 text-sm text-slate-500">Map each event and channel to a template and routing strategy.</p>
              </div>
              <Button label="Add policy" onClick={openNewPolicyForm} />
            </div>
            <div className="mt-4 overflow-x-auto rounded-2xl border border-slate-200">
              <table className="w-full min-w-[900px] text-left text-sm">
                <thead className="border-b bg-slate-50 text-slate-600">
                  <tr>
                    <th className="px-4 py-3">Notification event</th>
                    <th>Channel</th>
                    <th>Template key</th>
                    <th>Routing strategy</th>
                    <th>Priority</th>
                    <th>Max attempts</th>
                    <th>Status</th>
                    <th className="px-4 py-3 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {policies.length ? policies.map((item) => (
                    <tr className="border-b last:border-b-0" key={item.policyId}>
                      <td className="px-4 py-3 font-semibold text-slate-900">{label(item.notificationType)}</td>
                      <td>{label(item.channel)}</td>
                      <td>{item.templateKey || '—'}</td>
                      <td>{label(item.deliveryMode)}</td>
                      <td>{item.priority}</td>
                      <td>{item.maxAttempts}</td>
                      <td><Badge variant={item.enabled ? 'success' : 'neutral'}>{item.enabled ? 'Enabled' : 'Disabled'}</Badge></td>
                      <td className="px-4 py-3 text-right">
                        <Button label="Edit" variant="secondary" size="sm" onClick={() => openEditPolicyForm(item)} />
                      </td>
                    </tr>
                  )) : (
                    <tr><td colSpan="8" className="px-4 py-8 text-center text-slate-500">No delivery policies found. Add a policy to configure event routing.</td></tr>
                  )}
                </tbody>
              </table>
            </div>
          </div>
        )}

        {CHANNELS[activeSection] && (
        <div className="space-y-6 p-5">
          <div className="flex flex-wrap items-end justify-between gap-4">
            <div>
              <h2 className="text-xl font-bold text-slate-950">{config.title}</h2>
              <p className="mt-1 text-sm text-slate-500">{config.subtitle}</p>
            </div>
            <Button label={`Add ${activeChannel.toLowerCase()} template`} onClick={() => setShowCreate(true)} />
          </div>

          {activeChannel === 'WHATSAPP' && (
            <Alert type={providerStatus?.configured ? 'success' : 'error'}>
              {providerStatus?.configured
                ? 'MSG91 WhatsApp provider credentials are configured.'
                : 'Set MSG91_WHATSAPP_ENABLED=true, MSG91_WHATSAPP_AUTH_KEY and MSG91_WHATSAPP_INTEGRATED_NUMBER in the backend environment.'}
            </Alert>
          )}

          <div>
            <h3 className="mb-3 text-sm font-bold uppercase tracking-wide text-slate-500">Required release workflow</h3>
            <Lifecycle channel={activeChannel} />
          </div>

          {activeChannel === 'WHATSAPP' && (
            <div className="flex justify-end gap-2">
              <Button
                label={syncingAllTemplates ? 'Syncing all…' : 'Sync All'}
                variant="secondary"
                disabled={saving || syncingAllTemplates || syncingWithProvider || syncingTemplateId !== null || channelTemplates.length === 0}
                onClick={syncAllTemplates}
              />
              <Button
                label={syncingWithProvider ? 'Syncing with provider…' : 'Sync with provider'}
                variant="secondary"
                disabled={saving || syncingAllTemplates || syncingWithProvider || syncingTemplateId !== null || !providerStatus?.configured}
                onClick={syncTemplatesWithProvider}
              />
            </div>
          )}

          <div className="overflow-x-auto rounded-2xl border border-slate-200">
            <table className="w-full min-w-[900px] text-left text-sm">
              <thead className="border-b bg-slate-50 text-slate-600">
                <tr>
                  <th className="px-4 py-3">Template key</th>
                  <th>Notification event</th>
                  <th>Provider name</th>
                  <th>Language</th>
                  <th>Version</th>
                  <th>Provider Status</th>
                  <th className="px-4 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody>
                {channelTemplates.length ? channelTemplates.map((item) => (
                  <tr className="border-b last:border-b-0" key={item.templateId}>
                    <td className="px-4 py-3 font-semibold text-slate-900">{item.templateKey}</td>
                    <td>{label(item.notificationType)}</td>
                    <td>{item.providerTemplateId || '—'}</td>
                    <td>{item.locale}</td>
                    <td>v{item.version}</td>
                    <td><Badge variant={statusVariant(item.approvalStatus)}>{label(item.approvalStatus)}</Badge></td>
                    <td className="px-4 py-3">
                      <div className="relative flex justify-end" ref={openActionMenuId === item.templateId ? actionMenuRef : null}>
                        <button
                          type="button"
                          aria-label={`Actions for ${item.templateKey}`}
                          aria-haspopup="menu"
                          aria-expanded={openActionMenuId === item.templateId}
                          onClick={() => setOpenActionMenuId((currentId) => (
                            currentId === item.templateId ? null : item.templateId
                          ))}
                          className="flex h-9 w-9 items-center justify-center rounded-full text-slate-600 transition hover:bg-slate-100 hover:text-slate-950 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-sky-500"
                        >
                          <svg aria-hidden="true" viewBox="0 0 24 24" className="h-5 w-5" fill="currentColor">
                            <circle cx="12" cy="5" r="1.8" />
                            <circle cx="12" cy="12" r="1.8" />
                            <circle cx="12" cy="19" r="1.8" />
                          </svg>
                        </button>
                        {openActionMenuId === item.templateId && (
                          <div role="menu" className="absolute right-0 top-full z-30 mt-1 w-56 rounded-xl border border-slate-200 bg-white py-1 shadow-xl">
                            <button
                              type="button"
                              role="menuitem"
                              className="flex w-full items-center gap-3 px-4 py-3 text-left text-sm text-slate-700 hover:bg-slate-50"
                              onClick={() => {
                                setOpenActionMenuId(null)
                                setMappingEvent('')
                                setSelectedTemplate(item)
                              }}
                            >
                              <svg aria-hidden="true" viewBox="0 0 24 24" className="h-4 w-4 shrink-0" fill="none" stroke="currentColor" strokeWidth="1.8">
                                <path d="M2.25 12s3.5-6.75 9.75-6.75S21.75 12 21.75 12s-3.5 6.75-9.75 6.75S2.25 12 2.25 12Z" />
                                <circle cx="12" cy="12" r="3" />
                              </svg>
                              View
                            </button>
                            {item.channel === 'WHATSAPP' && (
                              <button
                                type="button"
                                role="menuitem"
                                disabled={item.approvalStatus !== 'APPROVED'}
                                title={item.approvalStatus !== 'APPROVED' ? 'Provider approval is required before testing' : undefined}
                                className="flex w-full items-center gap-3 px-4 py-3 text-left text-sm text-slate-700 hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-50"
                                onClick={() => openTemplateTest(item)}
                              >
                                <svg aria-hidden="true" viewBox="0 0 24 24" className="h-4 w-4 shrink-0" fill="none" stroke="currentColor" strokeWidth="1.8">
                                  <path strokeLinecap="round" strokeLinejoin="round" d="M8 5h8M8 9h8M8 13h5m-8 8h14a2 2 0 0 0 2-2V5a2 2 0 0 0-2-2H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2Z" />
                                </svg>
                                Test template
                              </button>
                            )}
                            {item.channel === 'WHATSAPP' && (
                              <button
                                type="button"
                                role="menuitem"
                                disabled={syncingAllTemplates || syncingWithProvider || syncingTemplateId !== null}
                                className="flex w-full items-center gap-3 px-4 py-3 text-left text-sm text-slate-700 hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-50"
                                onClick={() => {
                                  setOpenActionMenuId(null)
                                  syncTemplate(item.templateId)
                                }}
                              >
                                <svg aria-hidden="true" viewBox="0 0 24 24" className="h-4 w-4 shrink-0" fill="none" stroke="currentColor" strokeWidth="1.8">
                                  <path strokeLinecap="round" strokeLinejoin="round" d="M20 7v5h-5M4 17v-5h5m10.5-1A7.5 7.5 0 0 0 6.7 6.7L4 9m16 6-2.7 2.3A7.5 7.5 0 0 1 4.5 13" />
                                </svg>
                                {syncingTemplateId === item.templateId ? 'Syncing provider status…' : 'Sync provider status'}
                              </button>
                            )}
                          </div>
                        )}
                      </div>
                    </td>
                  </tr>
                )) : (
                  <tr>
                    <td colSpan="7" className="px-4 py-10 text-center text-slate-500">
                      No {label(activeChannel)} templates found.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </div>
        )}
      </section>

      <CenteredModal
        open={showAddEvent}
        onClose={() => setShowAddEvent(false)}
        maxWidth="max-w-lg"
      >
        <form onSubmit={createEvent} className="rounded-2xl bg-white p-6 shadow-2xl">
          <h2 className="text-xl font-bold text-slate-950">Add notification event</h2>
          <p className="mt-1 text-sm text-slate-500">The event will be available for templates and delivery policies.</p>
          <label className="mt-5 block text-sm font-medium">Event name
            <input
              required
              maxLength={100}
              placeholder="e.g. Rent Reminder"
              className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2"
              value={eventName}
              onChange={(event) => setEventName(event.target.value)}
            />
            <span className="mt-1 block text-xs font-normal text-slate-500">Saved as an uppercase event key; spaces become underscores.</span>
          </label>
          <div className="mt-6 flex justify-end gap-3">
            <Button label="Cancel" variant="secondary" onClick={() => setShowAddEvent(false)} />
            <Button label={saving ? 'Adding…' : 'Save event'} type="submit" disabled={saving || !eventName.trim()} />
          </div>
        </form>
      </CenteredModal>

      <CenteredModal
        open={showPolicyForm}
        onClose={() => setShowPolicyForm(false)}
        maxWidth="max-w-3xl"
      >
        <form onSubmit={savePolicy} className="max-h-[85vh] overflow-y-auto rounded-2xl bg-white p-6 shadow-2xl">
          <h2 className="text-xl font-bold text-slate-950">Delivery policy</h2>
          <p className="mt-1 text-sm text-slate-500">Choose an event, channel, template, and routing strategy.</p>
          <div className="mt-5 grid gap-4 md:grid-cols-2">
            <label className="text-sm font-medium">Notification event
              <select required className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" value={policy.notificationType} onChange={(event) => setPolicy({ ...policy, notificationType: event.target.value, templateKey: '' })}>
                <option value="">Select an event</option>
                {eventOptions.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
              </select>
            </label>
            <SelectField label="Channel" required value={policy.channel} onChange={(event) => setPolicy({ ...policy, channel: event.target.value, templateKey: '' })} options={Object.keys(CHANNELS).map((item) => ({ value: item, label: item }))} />
            <SelectField label="Template key" placeholder="No template mapped" value={policy.templateKey} onChange={(event) => setPolicy({ ...policy, templateKey: event.target.value })} options={policyTemplateOptions} />
            <SelectField label="Routing strategy" required value={policy.deliveryMode} onChange={(event) => setPolicy({ ...policy, deliveryMode: event.target.value })} options={MODES.map((item) => ({ value: item, label: label(item) }))} />
            <label className="text-sm font-medium">Priority
              <input required min="1" max="99" type="number" className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" value={policy.priority} onChange={(event) => setPolicy({ ...policy, priority: event.target.value })} />
            </label>
            <label className="text-sm font-medium">Max attempts
              <input required min="1" max="10" type="number" className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" value={policy.maxAttempts} onChange={(event) => setPolicy({ ...policy, maxAttempts: event.target.value })} />
            </label>
            <label className="flex items-center gap-2 text-sm font-semibold md:col-span-2">
              <input type="checkbox" checked={policy.enabled} onChange={(event) => setPolicy({ ...policy, enabled: event.target.checked })} />
              Enabled
            </label>
          </div>
          <div className="mt-6 flex justify-end gap-3">
            <Button label="Cancel" variant="secondary" onClick={() => setShowPolicyForm(false)} />
            <Button label={saving ? 'Saving…' : 'Save policy'} type="submit" disabled={saving || !eventOptions.length} />
          </div>
        </form>
      </CenteredModal>

      <CenteredModal open={showCreate} onClose={() => setShowCreate(false)} maxWidth="max-w-4xl">
        {activeChannel === 'WHATSAPP' ? (
          <form onSubmit={createTemplate} className="overflow-hidden rounded-2xl bg-white shadow-2xl">
            <div className="flex items-center justify-between border-b px-6 py-4">
              <div>
                <h2 className="text-xl font-bold text-slate-950">Create WhatsApp Template</h2>
                <p className="mt-1 text-xs text-slate-500">Configure and submit the template for MSG91/Meta approval.</p>
              </div>
              <button type="button" aria-label="Close" onClick={() => setShowCreate(false)} className="rounded-lg p-2 text-2xl leading-none text-slate-500 hover:bg-slate-100">×</button>
            </div>

            <div className="grid max-h-[72vh] grid-cols-1 overflow-y-auto lg:grid-cols-[minmax(420px,1fr)_300px]">
              <div className="space-y-6 p-6">
                <section>
                  <div className="grid gap-4 sm:grid-cols-2">
                    <label className="text-sm font-medium">Name *
                      <input required placeholder="rent_reminder" className="mt-2 h-11 w-full rounded-lg border border-slate-300 px-3 text-slate-950 outline-none focus:border-sky-500 focus:ring-2 focus:ring-sky-100" value={template.providerTemplateId} onChange={(event) => updateTemplate({ providerTemplateId: event.target.value })} />
                    </label>
                    <label className="text-sm font-medium">Category
                      <select className="mt-2 h-11 w-full rounded-lg border border-slate-300 px-3 text-slate-950 outline-none focus:border-sky-500 focus:ring-2 focus:ring-sky-100" value={template.providerCategory} onChange={(event) => updateTemplate({ providerCategory: event.target.value })}>
                        <option value="UTILITY">Utility</option>
                        <option value="MARKETING">Marketing</option>
                        <option value="AUTHENTICATION">Authentication</option>
                      </select>
                    </label>
                    <label className="text-sm font-medium">Notification event
                      <select required className="mt-2 h-11 w-full rounded-lg border border-slate-300 px-3 text-slate-950 outline-none focus:border-sky-500 focus:ring-2 focus:ring-sky-100" value={template.notificationType} onChange={(event) => chooseEvent(event.target.value)}>
                        <option value="">Select an event</option>
                        {eventOptions.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
                      </select>
                    </label>
                    <SelectField label="Language" value={template.locale} onChange={(event) => updateTemplate({ locale: event.target.value })} options={[{ value: 'en', label: 'English' }, { value: 'hi', label: 'Hindi' }]} />
                    <p className="self-center text-xs text-slate-500 sm:col-span-2">Template key and version are generated automatically from the event, channel, language, and provider template name.</p>
                  </div>
                </section>

                <section className="border-t border-slate-200 pt-5">
                  <h3 className="font-semibold text-slate-950">Header <span className="font-normal text-slate-500">(Optional)</span></h3>
                  <p className="mt-1 text-sm text-slate-500">Add a title or media for the top of this template.</p>
                  <div className="mt-3 grid gap-3 sm:grid-cols-[180px_1fr]">
                    <select className="h-11 rounded-lg border border-slate-300 px-3 text-slate-950" value={template.headerText ? 'TEXT' : 'NONE'} onChange={(event) => updateTemplate({ headerText: event.target.value === 'NONE' ? '' : template.headerText || 'Header' })}>
                      <option value="NONE">None</option>
                      <option value="TEXT">Text</option>
                    </select>
                    {template.headerText && (
                      <div className="grid gap-2">
                        <input placeholder="Enter text in English" className="h-11 rounded-lg border border-slate-300 px-3" value={template.headerText} onChange={(event) => updateTemplate({ headerText: event.target.value, headerExample: event.target.value.match(/\{[a-zA-Z][a-zA-Z0-9_]*\}/) ? template.headerExample : '' })} />
                        {template.headerText.match(/\{[a-zA-Z][a-zA-Z0-9_]*\}/) && (
                          <input required placeholder="Header approval example, e.g. Rent Reminder" className="h-11 rounded-lg border border-slate-300 px-3" value={template.headerExample} onChange={(event) => updateTemplate({ headerExample: event.target.value })} />
                        )}
                      </div>
                    )}
                  </div>
                </section>

                <section className="border-t border-slate-200 pt-5">
                  <div className="flex items-center justify-between">
                    <div>
                      <h3 className="font-semibold text-slate-950">Body *</h3>
                      <p className="mt-1 text-sm text-slate-500">Enter the text for the message.</p>
                    </div>
                    <label className="text-sm font-medium">Variable Type
                      <select
                        className="ml-2 h-10 rounded-lg border border-slate-300 bg-white px-3"
                        value={template.variableType}
                        onChange={(event) => updateTemplate({ variableType: event.target.value })}
                      >
                        <option value="NUMBER">Number</option>
                        <option value="NAME">Name</option>
                      </select>
                    </label>
                  </div>
                  <textarea required aria-invalid={Boolean(variableTypeError)} className={`mt-3 min-h-36 w-full rounded-lg border px-3 py-3 outline-none focus:ring-2 ${variableTypeError ? 'border-rose-400 focus:border-rose-400 focus:ring-rose-100' : 'border-slate-300 focus:border-sky-500 focus:ring-sky-100'}`} value={template.body} onChange={(event) => updateBody(event.target.value)} placeholder="Enter text in English" />
                  {variableTypeError && <p className="mt-2 text-sm text-rose-600">{variableTypeError}</p>}
                  {!variableTypeError && <p className="mt-2 text-xs text-slate-500">{template.variableType === 'NUMBER' ? 'Use {{1}}, {{2}}, etc. Placeholders must be sequential.' : 'Use named placeholders such as {tenantName}.'}</p>}
                  <div className="mt-3 flex flex-wrap items-center gap-2">
                    <button
                      type="button"
                      className="rounded-lg border border-slate-200 px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
                      onClick={() => {
                        if (template.variableType === 'NUMBER') {
                          const nextNumber = Math.max(0, ...numberedVariables(template.body)) + 1
                          updateBody(`${template.body}${template.body.trim() ? ' ' : ''}{{${nextNumber}}}`)
                        } else {
                          updateBody(insertVariable(template.body, 'tenantName'))
                        }
                      }}
                    >
                      {template.variableType === 'NUMBER' ? '+ Add {{N}}' : '+ Add tenantName'}
                    </button>
                    {variables.map((name) => (
                      <button key={name} type="button" className="rounded-lg border border-slate-200 px-3 py-2 text-sm font-mono text-slate-700 hover:bg-slate-50" onClick={() => updateBody(template.variableType === 'NUMBER' ? `${template.body}${template.body.trim() ? ' ' : ''}{{${name.replace('var', '')}}}` : insertVariable(template.body, name))}>{template.variableType === 'NUMBER' ? `{{${name.replace('var', '')}}}` : '{' + name + '}'}</button>
                    ))}
                  </div>
                  {variables.length > 0 && (
                    <div className="mt-4 grid gap-3">
                      <p className="text-sm font-medium text-slate-700">Body approval examples</p>
                      {variables.map((name) => (
                        <label key={name} className="grid gap-1 text-xs text-slate-500">
                          {name}
                          <input
                            required
                            maxLength={500}
                            className="h-11 rounded-lg border border-slate-300 px-3 text-sm text-slate-950"
                            value={parseObject(template.bodyExamplesJson)[name] || ''}
                            placeholder={`Example for ${name}`}
                            onChange={(event) => {
                              const examples = parseObject(template.bodyExamplesJson)
                              examples[name] = event.target.value
                              updateTemplate({ bodyExamplesJson: JSON.stringify(examples) })
                            }}
                          />
                        </label>
                      ))}
                    </div>
                  )}
                </section>

                <section className="border-t border-slate-200 pt-5">
                  <h3 className="font-semibold text-slate-950">Footer <span className="font-normal text-slate-500">(Optional)</span></h3>
                  <p className="mt-1 text-sm text-slate-500">Add a short line to the bottom of the template.</p>
                  <input placeholder="Enter footer text" className="mt-3 h-11 w-full rounded-lg border border-slate-300 px-3" value={template.footerText} onChange={(event) => updateTemplate({ footerText: event.target.value })} />
                </section>

                <section className="border-t border-slate-200 pt-5">
                  <div className="flex items-center justify-between">
                    <div>
                      <h3 className="font-semibold text-slate-950">Buttons <span className="font-normal text-slate-500">(Optional)</span></h3>
                      <p className="mt-1 text-sm text-slate-500">Create buttons for customers to respond or take action.</p>
                    </div>
                    <div className="relative" ref={buttonMenuRef}>
                      <button
                        type="button"
                        className="inline-flex h-9 items-center justify-center gap-2 rounded-lg bg-sky-700 px-3 text-sm font-semibold text-white transition hover:bg-sky-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-sky-500/50"
                        aria-expanded={showButtonMenu}
                        onClick={() => setShowButtonMenu((open) => !open)}
                      >
                        + Add Button
                      </button>
                      {showButtonMenu && (
                        <div role="menu" className="absolute right-0 z-20 mt-1 w-64 rounded-lg border border-slate-200 bg-white py-2 shadow-xl">
                          <p className="px-4 py-2 text-sm font-bold text-slate-700">Quick Reply Button</p>
                          <button
                            type="button"
                            role="menuitem"
                            disabled={quickReplyCount >= 3}
                            className="w-full px-4 py-3 text-left text-sm text-slate-700 hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-50"
                            onClick={() => {
                              updateTemplate({ buttonsJson: JSON.stringify([...templateButtons, { type: 'QUICK_REPLY', text: '' }]) })
                              setShowButtonMenu(false)
                            }}
                          >
                            Custom
                            <span className="mt-1 block text-xs text-slate-500">3 buttons maximum</span>
                          </button>
                          <div className="mx-2 border-t border-slate-200" />
                          <p className="px-4 py-2 text-sm font-bold text-slate-700">Call-To-Action Buttons</p>
                          <button
                            type="button"
                            role="menuitem"
                            disabled={phoneButtonCount >= 1}
                            className="w-full px-4 py-3 text-left text-sm text-slate-700 hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-50"
                            onClick={() => {
                              updateTemplate({ buttonsJson: JSON.stringify([...templateButtons, { type: 'PHONE_NUMBER', text: '', phone_number: '' }]) })
                              setShowButtonMenu(false)
                            }}
                          >
                            Call Phone Number
                            <span className="mt-1 block text-xs text-slate-500">1 button maximum</span>
                          </button>
                          <button
                            type="button"
                            role="menuitem"
                            disabled={websiteButtonCount >= 2}
                            className="w-full px-4 py-3 text-left text-sm text-slate-700 hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-50"
                            onClick={() => {
                              updateTemplate({ buttonsJson: JSON.stringify([...templateButtons, { type: 'URL', text: '', url: '' }]) })
                              setShowButtonMenu(false)
                            }}
                          >
                            Visit Website
                            <span className="mt-1 block text-xs text-slate-500">2 buttons maximum</span>
                          </button>
                        </div>
                      )}
                    </div>
                  </div>
                  <div className="mt-4 space-y-3">
                    {templateButtons.map((button, index) => (
                      <div key={index} className="grid gap-3 rounded-xl border border-slate-200 p-3 sm:grid-cols-[1fr_36px]">
                        <div className="grid gap-3 sm:grid-cols-2">
                          <input placeholder={button.type === 'PHONE_NUMBER' ? 'Call button text' : button.type === 'URL' ? 'Website button text' : 'Quick reply text'} maxLength={25} className="h-11 rounded-lg border border-slate-300 px-3" value={button.text || ''} onChange={(event) => {
                          const buttons = parseButtons(template.buttonsJson)
                          buttons[index] = { ...buttons[index], text: event.target.value }
                          updateTemplate({ buttonsJson: JSON.stringify(buttons) })
                          }} />
                          {button.type === 'URL' && (
                            <div className="grid gap-2">
                              <input placeholder="https://example.com/activate/{activationToken}" maxLength={2000} className="h-11 rounded-lg border border-slate-300 px-3" value={button.url || ''} onChange={(event) => {
                                const buttons = parseButtons(template.buttonsJson)
                                buttons[index] = { ...buttons[index], url: event.target.value }
                                updateTemplate({ buttonsJson: JSON.stringify(buttons) })
                              }} />
                              {/\{[a-zA-Z][a-zA-Z0-9_]*\}/.test(button.url || '') && (
                                <input
                                  required
                                  maxLength={2000}
                                  placeholder="Approval example: https://example.com/activate/abc123"
                                  className="h-11 rounded-lg border border-slate-300 px-3"
                                  value={button.example || ''}
                                  onChange={(event) => {
                                    const buttons = parseButtons(template.buttonsJson)
                                    buttons[index] = { ...buttons[index], example: event.target.value }
                                    updateTemplate({ buttonsJson: JSON.stringify(buttons) })
                                  }}
                                />
                              )}
                            </div>
                          )}
                          {button.type === 'PHONE_NUMBER' && (
                            <input placeholder="Phone number (include country code)" maxLength={20} className="h-11 rounded-lg border border-slate-300 px-3" value={button.phone_number || ''} onChange={(event) => {
                              const buttons = parseButtons(template.buttonsJson)
                              buttons[index] = { ...buttons[index], phone_number: event.target.value }
                              updateTemplate({ buttonsJson: JSON.stringify(buttons) })
                            }} />
                          )}
                        </div>
                        <button type="button" aria-label="Remove button" className="flex h-11 items-center justify-center rounded-lg text-slate-400 hover:bg-rose-50 hover:text-rose-600" onClick={() => {
                          const buttons = templateButtons.filter((_, buttonIndex) => buttonIndex !== index)
                          updateTemplate({ buttonsJson: JSON.stringify(buttons) })
                        }}>×</button>
                      </div>
                    ))}
                  </div>
                </section>
              </div>

              <aside className="min-w-0 border-t border-slate-200 bg-slate-50 p-5 lg:border-l lg:border-t-0">
                <p className="font-semibold text-slate-950">Preview</p>
                <div className="mt-4 rounded-2xl bg-[#e9ddca] p-3">
                  <div className="min-w-0 rounded-lg bg-white p-3 shadow-sm">
                    {template.headerText && <p className="mb-2 break-words font-semibold text-slate-950">{wrapLongPreviewWords(template.headerText)}</p>}
                    <p className="whitespace-pre-wrap break-words text-sm leading-6 text-slate-800">
                      {wrapLongPreviewWords((template.body || 'Template body preview').replace(/\{([a-zA-Z][a-zA-Z0-9_]*)}/g, (_match, name) => `{{${name}}}`))}
                    </p>
                    {template.footerText && <p className="mt-3 break-words text-xs text-slate-500">{wrapLongPreviewWords(template.footerText)}</p>}
                    {parseButtons(template.buttonsJson).length > 0 && (
                      <div className="mt-3 space-y-1 border-t pt-2">
                        {parseButtons(template.buttonsJson).map((button, index) => {
                          const text = button.text || 'Button text'
                          return (
                            <div key={index} className="break-words text-center text-sm font-semibold text-sky-600">{wrapLongPreviewWords(text)}</div>
                          )
                        })}
                      </div>
                    )}
                  </div>
                </div>
              </aside>
            </div>

            <div className="flex items-center justify-between border-t px-6 py-4">
              <p className="text-xs text-slate-500">WhatsApp templates are reviewed by Meta and may take 24–72 hours.</p>
              <div className="flex gap-3">
                <Button label="Cancel" type="button" variant="secondary" onClick={() => setShowCreate(false)} />
                <Button label={saving ? 'Saving…' : 'Save'} type="submit" disabled={saving || !template.providerTemplateId || !template.body || Boolean(variableTypeError)} />
              </div>
            </div>
          </form>
        ) : (
          <form onSubmit={createTemplate} className="max-h-[85vh] overflow-y-auto rounded-3xl bg-white p-6 shadow-2xl">
            <div className="mb-5">
              <h2 className="text-xl font-bold text-slate-950">Add {label(activeChannel)} template</h2>
              <p className="mt-1 text-sm text-slate-500">Create a provider submission-ready version.</p>
            </div>
            <div className="grid gap-4 md:grid-cols-2">
              <label className="text-sm font-medium">Notification event
                <select required className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" value={template.notificationType} onChange={(event) => chooseEvent(event.target.value)}>
                  <option value="">Select an event</option>
                  {eventOptions.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
                </select>
              </label>
              {activeChannel === 'SMS' && (
                <>
                  <label className="text-sm font-medium">MSG91 Flow template ID<input required placeholder="MSG91 Flow ID" className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" value={template.providerTemplateId} onChange={(event) => updateTemplate({ providerTemplateId: event.target.value })} /></label>
                  <label className="text-sm font-medium">DLT entity ID<input required placeholder="Registered entity ID" className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" value={template.dltEntityId} onChange={(event) => updateTemplate({ dltEntityId: event.target.value })} /></label>
                  <label className="text-sm font-medium">DLT header / sender ID<input required placeholder="Sender header" className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" value={template.dltHeaderId} onChange={(event) => updateTemplate({ dltHeaderId: event.target.value })} /></label>
                </>
              )}
              {activeChannel === 'EMAIL' && (
                <label className="text-sm font-medium md:col-span-2">Template subject<input required className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2" value={template.providerTemplateId} onChange={(event) => updateTemplate({ providerTemplateId: event.target.value })} /></label>
              )}
              <p className="text-xs text-slate-500 md:col-span-2">Template key and version are generated automatically and remain stable across versions.</p>
            </div>
            <label className="mt-4 block text-sm font-medium">Message body
              <textarea required className="mt-1 min-h-36 w-full rounded-lg border border-slate-300 px-3 py-2" value={template.body} onChange={(event) => updateBody(event.target.value)} />
            </label>
            <div className="mt-6 flex justify-end gap-3">
              <Button label="Cancel" variant="secondary" type="button" onClick={() => setShowCreate(false)} />
              <Button label={saving ? 'Creating…' : `Add ${activeChannel.toLowerCase()} template`} type="submit" disabled={saving} />
            </div>
          </form>
        )}
      </CenteredModal>

      <CenteredModal open={!!selectedTemplate} onClose={() => setSelectedTemplate(null)} maxWidth="max-w-3xl">
        {selectedTemplate && (
          <div className="max-h-[calc(100vh-2rem)] overflow-y-auto overscroll-contain rounded-3xl bg-white p-4 shadow-2xl sm:p-6">
            <div className="flex min-w-0 flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
              <div className="min-w-0">
                <h2 className="break-words text-lg font-bold text-slate-950 [overflow-wrap:anywhere] sm:text-xl">{selectedTemplate.templateKey}</h2>
                <p className="mt-1 break-words text-sm text-slate-500 [overflow-wrap:anywhere]">{label(selectedTemplate.notificationType)} · v{selectedTemplate.version}</p>
              </div>
              <div className="shrink-0 self-start">
                <Badge variant={statusVariant(selectedTemplate.approvalStatus)}>{label(selectedTemplate.approvalStatus)}</Badge>
              </div>
            </div>
            <dl className="mt-5 grid min-w-0 gap-3 sm:grid-cols-2">
              {[
                ['Template ID', selectedTemplate.templateId],
                ['Channel', label(selectedTemplate.channel)],
                ['Language', selectedTemplate.locale],
                ['Variable type', label(selectedTemplate.variableType)],
                ['Allowed variables', parseStringList(selectedTemplate.allowedVariables).join(', ')],
                ...(selectedTemplate.channel === 'EMAIL' ? [] : [['Provider name', selectedTemplate.providerTemplateId]]),
                ['Provider status', selectedTemplate.providerStatus],
                ['Category', selectedTemplate.providerCategory],
                ['Created by', selectedTemplate.createdBy],
                ['Updated by', selectedTemplate.updatedBy],
                ['DLT entity ID', selectedTemplate.dltEntityId],
                ['DLT header / sender ID', selectedTemplate.dltHeaderId],
                ['Header example', selectedTemplate.headerExample],
                ['Approved by', selectedTemplate.approvedBy],
                ['Approved at', formatDateTime(selectedTemplate.approvedAt)],
                ['Created at', formatDateTime(selectedTemplate.createdAt)],
                ['Updated at', formatDateTime(selectedTemplate.updatedAt)],
              ].map(([field, value]) => (
                <div className="min-w-0 rounded-lg bg-slate-50 p-3" key={field}>
                  <dt className="text-xs font-bold uppercase text-slate-500">{field}</dt>
                  <dd className="mt-1 break-words text-sm text-slate-800 [overflow-wrap:anywhere]">{value || '—'}</dd>
                </div>
              ))}
            </dl>
            {selectedTemplate.notificationType === 'MSG91_IMPORTED' && (
              <div className="mt-5 rounded-xl border border-amber-200 bg-amber-50 p-4">
                <p className="text-sm font-semibold text-amber-950">Map imported template to a business event</p>
                <p className="mt-1 text-xs text-amber-800">Its template key was generated from the provider name and language. Mapping the event does not enable delivery until a policy selects that key.</p>
                <div className="mt-3 flex flex-wrap items-end gap-2">
                  <SelectField
                    className="min-w-0 flex-1"
                    label="Notification event"
                    value={mappingEvent}
                    onChange={(event) => setMappingEvent(event.target.value)}
                    options={eventOptions}
                    placeholder="Select an event"
                  />
                  <Button label={saving ? 'Mapping…' : 'Map event'} disabled={saving || !mappingEvent} onClick={assignTemplateEvent} />
                </div>
              </div>
            )}
            <section className="mt-5 min-w-0" aria-label="Message preview">
              <p className="text-sm font-semibold text-slate-950">Message preview</p>
              <div className={`mt-3 rounded-2xl p-3 sm:p-4 ${selectedTemplate.channel === 'WHATSAPP' ? 'bg-[#e9ddca]' : 'bg-slate-100'}`}>
                <div className="min-w-0 rounded-xl bg-white p-4 shadow-sm">
                  {selectedTemplate.channel === 'EMAIL' && (
                    <div className="mb-3 border-b border-slate-100 pb-3">
                      <p className="text-xs font-bold uppercase text-slate-500">Subject</p>
                      <p className="mt-1 break-words text-sm font-semibold text-slate-900 [overflow-wrap:anywhere]">
                        {selectedTemplate.providerTemplateId || '—'}
                      </p>
                    </div>
                  )}
                  {selectedTemplate.headerText && (
                    <p className="mb-2 break-words font-semibold text-slate-950 [overflow-wrap:anywhere]">
                      {wrapLongPreviewWords(selectedTemplate.headerText)}
                    </p>
                  )}
                  <p className="whitespace-pre-wrap break-words text-sm leading-6 text-slate-800 [overflow-wrap:anywhere]">
                    {wrapLongPreviewWords(previewBody(selectedTemplate.body || '', selectedTemplate.variableType))}
                  </p>
                  {selectedTemplate.footerText && (
                    <p className="mt-3 break-words text-xs text-slate-500 [overflow-wrap:anywhere]">
                      {wrapLongPreviewWords(selectedTemplate.footerText)}
                    </p>
                  )}
                  {parseButtons(selectedTemplate.buttonsJson).length > 0 && (
                    <div className="mt-3 space-y-2 border-t pt-2">
                      {parseButtons(selectedTemplate.buttonsJson).map((button, index) => {
                        const action = button.type === 'URL'
                          ? button.url
                          : button.type === 'PHONE_NUMBER'
                            ? button.phone_number
                            : ''
                        return (
                          <div key={`${button.type || 'button'}-${index}`} className="min-w-0 rounded-lg border border-slate-100 px-2 py-2 text-center">
                            <p className="break-words text-sm font-semibold text-sky-700 [overflow-wrap:anywhere]">
                              {button.text || 'Button'}
                            </p>
                            <p className="mt-1 break-words text-xs text-slate-500 [overflow-wrap:anywhere]">
                              {label(button.type)}{action ? ` · ${action}` : ''}
                            </p>
                          </div>
                        )
                      })}
                    </div>
                  )}
                </div>
              </div>
            </section>
            {selectedTemplate.providerStatusReason && (
              <div className="mt-5">
                <Alert type="error">Provider reason: {selectedTemplate.providerStatusReason}</Alert>
              </div>
            )}
            <div className="mt-6 flex flex-wrap justify-end gap-3">
              {selectedTemplate.channel === 'WHATSAPP' && (
                <Button
                  label={syncingAllTemplates || syncingTemplateId === selectedTemplate.templateId ? 'Syncing…' : 'Sync provider status'}
                  variant="secondary"
                  disabled={syncingAllTemplates || syncingWithProvider || syncingTemplateId !== null}
                  onClick={() => syncTemplate(selectedTemplate.templateId)}
                />
              )}
              <Button label="Close" variant="secondary" onClick={() => setSelectedTemplate(null)} />
            </div>
          </div>
        )}
      </CenteredModal>

      <CenteredModal
        open={!!testingTemplate}
        onClose={() => {
          if (!sendingTest) setTestingTemplate(null)
        }}
        maxWidth="max-w-xl"
      >
        {testingTemplate && (
          <form onSubmit={submitTemplateTest} className="max-h-[calc(100vh-2rem)] overflow-y-auto rounded-2xl bg-white shadow-2xl">
            <div className="flex items-start justify-between gap-4 border-b border-slate-200 px-5 py-4">
              <div className="min-w-0">
                <h2 className="break-words text-lg font-bold text-slate-950">Test WhatsApp template</h2>
                <p className="mt-1 break-words text-sm text-slate-500 [overflow-wrap:anywhere]">
                  {testingTemplate.providerTemplateId} · {testingTemplate.locale}
                </p>
              </div>
              <button
                type="button"
                aria-label="Close"
                disabled={sendingTest}
                onClick={() => setTestingTemplate(null)}
                className="shrink-0 rounded-lg p-2 text-2xl leading-none text-slate-500 hover:bg-slate-100 disabled:opacity-50"
              >
                ×
              </button>
            </div>

            <div className="space-y-5 p-5">
              <div>
                <p className="mb-2 text-sm font-semibold text-slate-800">Message preview</p>
                <div className="rounded-2xl bg-[#e9ddca] p-3">
                  <div className="min-w-0 rounded-xl bg-white p-4 shadow-sm">
                    {testingTemplate.headerText && (
                      <p className="mb-2 break-words font-semibold text-slate-950 [overflow-wrap:anywhere]">
                        {wrapLongPreviewWords(testingTemplate.headerText)}
                      </p>
                    )}
                    <p className="whitespace-pre-wrap break-words text-sm leading-6 text-slate-800 [overflow-wrap:anywhere]">
                      {wrapLongPreviewWords(fillTestBody(
                        testingTemplate.body || '',
                        testVariables,
                        testingTemplate.variableType,
                      ))}
                    </p>
                    {testingTemplate.footerText && (
                      <p className="mt-3 break-words text-xs text-slate-500 [overflow-wrap:anywhere]">
                        {wrapLongPreviewWords(testingTemplate.footerText)}
                      </p>
                    )}
                  </div>
                </div>
              </div>

              {variableNames(testingTemplate.body || '').length > 0 && (
                <div className="grid gap-3 sm:grid-cols-2">
                  {variableNames(testingTemplate.body || '').map((name) => {
                    const displayName = testingTemplate.variableType === 'NUMBER' && /^var\d+$/.test(name)
                      ? `{{${name.slice(3)}}}`
                      : `{${name}}`
                    return (
                      <label key={name} className="min-w-0 text-sm font-medium text-slate-700">
                        {displayName}
                        <input
                          required
                          autoComplete="off"
                          className="mt-1 w-full min-w-0 rounded-lg border border-slate-300 px-3 py-2"
                          value={testVariables[name] || ''}
                          onChange={(event) => setTestVariables((current) => ({
                            ...current,
                            [name]: event.target.value,
                          }))}
                        />
                      </label>
                    )
                  })}
                </div>
              )}

              <label className="block text-sm font-medium text-slate-700">
                Recipient number
                <input
                  required
                  type="tel"
                  autoComplete="tel"
                  inputMode="tel"
                  pattern="[+0-9() .-]{10,24}"
                  placeholder="+919876543210"
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2"
                  value={testRecipientPhone}
                  onChange={(event) => setTestRecipientPhone(event.target.value)}
                />
              </label>
              <Alert type="warning">
                This sends a real WhatsApp message to the number entered above. Delivery is confirmed asynchronously by MSG91.
              </Alert>
            </div>

            <div className="flex flex-wrap justify-end gap-3 border-t border-slate-200 px-5 py-4">
              <Button
                label="Cancel"
                type="button"
                variant="secondary"
                disabled={sendingTest}
                onClick={() => setTestingTemplate(null)}
              />
              <Button
                label={sendingTest ? 'Sending and waiting for delivery…' : 'Send test message'}
                type="submit"
                disabled={sendingTest}
              />
            </div>
          </form>
        )}
      </CenteredModal>
    </div>
  )
}
