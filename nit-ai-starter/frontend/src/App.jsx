import { useContext, useEffect, useRef, useState } from 'react';
import { AuthContext } from './auth/AuthContext.jsx';
import { BrandLogo } from './components/BrandLogo.jsx';
import { ThemeToggle } from './theme/ThemeContext.jsx';
import {
  checkBackend,
  clearOutboundIdempotencyKey,
  createMessage,
  deleteMessage,
  generateDraft,
  generateAiImage,
  getAiProviders,
  getRecentActivity,
  getChannelStatus,
  getMessages,
  getUnresolvedOutboundActions,
  placeVoiceCall,
  reconcileOutboundAction,
  setAccessTokenProvider,
  sendWhatsAppMessage,
  sendAiChat,
  updateMessageStatus
} from './services/api.js';

const navigationItems = [
  { id: 'dashboard', label: 'Overview', icon: '▦' },
  { id: 'inbox', label: 'Approval inbox', icon: '✉' },
  { id: 'providers', label: 'AI providers', icon: '◈' },
  { id: 'channels', label: 'Connected channels', icon: '⌘' },
  { id: 'outbound', label: 'Outbound actions', icon: '↗' },
  { id: 'activity', label: 'Activity report', icon: '◷' },
  { id: 'profile', label: 'Profile & account', icon: '●' }
];

const additionalIntegrations = [
  {
    name: 'Google Gmail',
    type: 'Email',
    note: 'Requires a Google OAuth app and consented Gmail API mail scope.'
  },
  {
    name: 'Microsoft Outlook',
    type: 'Email',
    note: 'Requires a Microsoft Entra app and consented Microsoft Graph mail scope.'
  },
  {
    name: 'LinkedIn',
    type: 'Professional network',
    note: 'General messaging access is restricted and may require LinkedIn partner approval.'
  },
  {
    name: 'Facebook Messenger',
    type: 'Messaging',
    note: 'Requires a Meta app, approved page-messaging permissions, and user consent.'
  },
  {
    name: 'GitHub',
    type: 'Code hosting',
    note: 'Would connect repository issues or notifications; GitHub is not a direct messaging channel.'
  }
];

const VALID_TABS = new Set(['dashboard', 'inbox', 'providers', 'channels', 'outbound', 'activity', 'profile']);

function getTabFromHash() {
  const hash = window.location.hash.replace(/^#/, '');
  return VALID_TABS.has(hash) ? hash : 'dashboard';
}

function App() {
  const { getAccessToken, logout, user } = useContext(AuthContext);
  const [activeTab, setActiveTab] = useState(getTabFromHash);
  const [backend, setBackend] = useState('Checking...');
  const [messages, setMessages] = useState([]);
  const [activities, setActivities] = useState([]);
  const [outboundActions, setOutboundActions] = useState([]);
  const [providers, setProviders] = useState([]);
  const [channelStatus, setChannelStatus] = useState({});
  const [selectedProvider, setSelectedProvider] = useState('nvidia');
  const [chatMessages, setChatMessages] = useState([]);
  const [chatInput, setChatInput] = useState('');
  const [chatBusy, setChatBusy] = useState(false);
  const [chatError, setChatError] = useState('');
  const [chatAttachments, setChatAttachments] = useState([]);
  const [chatWebSearch, setChatWebSearch] = useState(false);
  const [chatMode, setChatMode] = useState('chat');
  const [copiedReplyIndex, setCopiedReplyIndex] = useState(null);
  const [imageConcept, setImageConcept] = useState({
    subject: '',
    style: 'Editorial photography',
    aspect: '1:1',
    lighting: 'Soft studio diffused',
    negativePrompt: ''
  });
  const [copiedStudioPrompt, setCopiedStudioPrompt] = useState(false);
  const [generatedImage, setGeneratedImage] = useState(null);
  const [imageBusy, setImageBusy] = useState(false);
  const chatTranscriptRef = useRef(null);
  const [phoneNumbers, setPhoneNumbers] = useState({});
  const [busyActions, setBusyActions] = useState({});
  const [feedback, setFeedback] = useState({});
  const [error, setError] = useState('');
  const [activityError, setActivityError] = useState('');
  const [outboundError, setOutboundError] = useState('');
  const [outboundLoading, setOutboundLoading] = useState(true);
  const [outboundFeedback, setOutboundFeedback] = useState('');
  const [reconciliation, setReconciliation] = useState({});
  const [inboxFilter, setInboxFilter] = useState('ALL');
  const [providerFilter, setProviderFilter] = useState('ALL');
  const [outboundFilter, setOutboundFilter] = useState('ALL');
  const [activityFilter, setActivityFilter] = useState('ALL');
  const [newMessage, setNewMessage] = useState({ sender: '', channel: 'WhatsApp', messageText: '' });
  const [creatingMessage, setCreatingMessage] = useState(false);

  useEffect(() => {
    const syncFromHistory = () => setActiveTab(getTabFromHash());
    window.addEventListener('popstate', syncFromHistory);
    window.addEventListener('hashchange', syncFromHistory);
    return () => {
      window.removeEventListener('popstate', syncFromHistory);
      window.removeEventListener('hashchange', syncFromHistory);
    };
  }, []);

  function navigateTab(tabId) {
    if (!VALID_TABS.has(tabId)) {
      return;
    }
    setActiveTab(tabId);
    const targetHash = `#${tabId}`;
    if (window.location.hash !== targetHash) {
      window.history.pushState({ tab: tabId }, '', targetHash);
    }
  }

  useEffect(() => {
    const el = chatTranscriptRef.current;
    if (el) {
      el.scrollTop = el.scrollHeight;
    }
  }, [chatMessages, chatBusy]);

  useEffect(() => {
    setAccessTokenProvider(getAccessToken);
    return () => setAccessTokenProvider(null);
  }, [getAccessToken]);

  useEffect(() => {
    void refreshWorkspace();
    void refreshProviders();
    void refreshChannels();
    void refreshActivity();
    void refreshOutboundActions();
  }, []);

  async function refreshWorkspace() {
    try {
      const [health, messageList] = await Promise.all([checkBackend(), getMessages()]);
      setBackend(health.status);
      setMessages(messageList);
      setError('');
    } catch {
      setBackend('Offline');
      setError('The local API is not responding. Start the full app with npm run dev, then retry.');
    }
  }

  async function refreshProviders() {
    try {
      setProviders(await getAiProviders());
      setFeedback((current) => ({ ...current, providers: '' }));
    } catch {
      setFeedback((current) => ({ ...current, providers: 'Could not load AI provider status.' }));
    }
  }

  async function refreshChannels() {
    try {
      setChannelStatus(await getChannelStatus());
      setFeedback((current) => ({ ...current, channels: '' }));
    } catch {
      setFeedback((current) => ({ ...current, channels: 'Could not load channel status.' }));
    }
  }

  async function refreshActivity() {
    try {
      setActivities(await getRecentActivity());
      setActivityError('');
    } catch {
      setActivityError('Could not load the activity report.');
    }
  }

  async function refreshOutboundActions() {
    setOutboundLoading(true);
    try {
      setOutboundActions(await getUnresolvedOutboundActions());
      setOutboundError('');
    } catch {
      setOutboundError('Could not load unresolved outbound actions.');
    } finally {
      setOutboundLoading(false);
    }
  }

  async function changeStatus(message, status) {
    setBusyActions((current) => ({ ...current, [message.id]: true }));
    setFeedback((current) => ({ ...current, [message.id]: '' }));
    try {
      const updated = await updateMessageStatus(message.id, status);
      setMessages((current) => current.map((item) => item.id === updated.id ? updated : item));
      if (message.status === 'APPROVED' && status === 'PENDING') {
        setFeedback((current) => ({ ...current, [message.id]: 'Approval revoked. Review the draft before approving it again.' }));
      }
    } catch (err) {
      setFeedback((current) => ({ ...current, [message.id]: err.message }));
    } finally {
      setBusyActions((current) => ({ ...current, [message.id]: false }));
      void refreshActivity();
    }
  }

  async function submitMessage(event) {
    event.preventDefault();
    setCreatingMessage(true);
    setFeedback((current) => ({ ...current, create: '' }));
    try {
      const created = await createMessage({
        sender: newMessage.sender.trim(),
        channel: newMessage.channel.trim(),
        messageText: newMessage.messageText
      });
      setMessages((current) => [created, ...current]);
      setNewMessage({ sender: '', channel: 'WhatsApp', messageText: '' });
      setInboxFilter('ALL');
      await refreshActivity();
    } catch (err) {
      setFeedback((current) => ({ ...current, create: err.message }));
    } finally {
      setCreatingMessage(false);
    }
  }

  async function createDraft(message) {
    setBusyActions((current) => ({ ...current, [message.id]: true }));
    setFeedback((current) => ({ ...current, [message.id]: '' }));
    try {
      const updated = await generateDraft(message.id, selectedProvider);
      setMessages((current) => current.map((item) => item.id === updated.id ? updated : item));
      setFeedback((current) => ({ ...current, [message.id]: 'Draft generated. Review it before approving.' }));
    } catch (err) {
      setFeedback((current) => ({ ...current, [message.id]: err.message }));
    } finally {
      setBusyActions((current) => ({ ...current, [message.id]: false }));
      void refreshActivity();
    }
  }

  async function removeMessage(message) {
    setBusyActions((current) => ({ ...current, [message.id]: true }));
    setFeedback((current) => ({ ...current, [message.id]: '' }));
    try {
      await deleteMessage(message.id);
      setMessages((current) => current.filter((item) => item.id !== message.id));
      void refreshActivity();
    } catch (err) {
      setFeedback((current) => ({ ...current, [message.id]: err.message }));
    } finally {
      setBusyActions((current) => ({ ...current, [message.id]: false }));
    }
  }

  async function sendMessage(message, action) {
    const phoneNumber = phoneNumbers[message.id] || '';
    const channel = action === 'whatsapp' ? 'WHATSAPP' : 'VOICE';
    setBusyActions((current) => ({ ...current, [message.id]: true }));
    setFeedback((current) => ({ ...current, [message.id]: '' }));
    try {
      const result = action === 'whatsapp'
        ? await sendWhatsAppMessage(message.id, phoneNumber)
        : await placeVoiceCall(message.id, phoneNumber);
      if (result.state === 'SUCCEEDED') {
        clearOutboundIdempotencyKey(message.id, channel);
        setFeedback((current) => ({
          ...current,
          [message.id]: `${action === 'whatsapp' ? 'WhatsApp message sent' : 'Call started'} (action #${result.actionId}, reference ${result.providerReference}).`
        }));
      } else {
        setFeedback((current) => ({
          ...current,
          [message.id]: `Action #${result.actionId} is ${result.state.toLowerCase()}. Do not start another action; check the provider and reconcile the outcome first.`
        }));
      }
    } catch (err) {
      if (err.actionState === 'FAILED') {
        clearOutboundIdempotencyKey(message.id, channel);
      }
      const messageText = err.actionState === 'UNKNOWN' || err.actionState === 'DISPATCHING'
        ? `${err.message} Action #${err.actionId} needs reconciliation.`
        : err.message;
      setFeedback((current) => ({ ...current, [message.id]: messageText }));
    } finally {
      setBusyActions((current) => ({ ...current, [message.id]: false }));
      void refreshActivity();
      void refreshOutboundActions();
    }
  }

  function updateReconciliation(actionId, changes) {
    setReconciliation((current) => ({
      ...current,
      [actionId]: { outcome: '', providerReference: '', confirmed: false, ...current[actionId], ...changes }
    }));
  }

  async function submitReconciliation(event, action) {
    event.preventDefault();
    const values = reconciliation[action.actionId];
    if (!values?.outcome || !values.confirmed) {
      return;
    }

    setBusyActions((current) => ({ ...current, [`outbound-${action.actionId}`]: true }));
    setOutboundFeedback('');
    try {
      await reconcileOutboundAction(action.actionId, values.outcome, values.providerReference || '');
      setOutboundActions((current) => current.filter((item) => item.actionId !== action.actionId));
      setOutboundFeedback(`Action #${action.actionId} was recorded as ${values.outcome}. No provider request was sent.`);
      setReconciliation((current) => ({ ...current, [action.actionId]: undefined }));
      void refreshActivity();
    } catch (err) {
      setOutboundFeedback(err.message);
    } finally {
      setBusyActions((current) => ({ ...current, [`outbound-${action.actionId}`]: false }));
    }
  }

  async function copyChatReply(text, index) {
    try {
      await navigator.clipboard?.writeText(text);
      setCopiedReplyIndex(index);
      window.setTimeout(() => setCopiedReplyIndex((current) => (current === index ? null : current)), 1800);
    } catch {
      // Clipboard may be unavailable in restricted contexts.
    }
  }

  function composeImagePrompt(concept) {
    const subject = concept.subject.trim();
    if (!subject) {
      return '';
    }
    const parts = [
      `Design a production-ready image generation prompt (${concept.aspect} aspect ratio, ${concept.style} style, ${concept.lighting} lighting) for: ${subject}`
    ];
    if (concept.negativePrompt.trim()) {
      parts.push(`Avoid: ${concept.negativePrompt.trim()}.`);
    }
    return parts.join(' ');
  }

  async function copyStudioPrompt() {
    const prompt = composeImagePrompt(imageConcept);
    if (!prompt) {
      return;
    }
    try {
      await navigator.clipboard?.writeText(prompt);
      setCopiedStudioPrompt(true);
      window.setTimeout(() => setCopiedStudioPrompt(false), 1800);
    } catch {
      // Clipboard may be unavailable in restricted contexts.
    }
  }

  async function submitImageConcept(event) {
    event.preventDefault();
    const prompt = composeImagePrompt(imageConcept);
    if (!prompt || !chatProvider?.configured) {
      return;
    }
    const userMessage = { role: 'user', content: prompt, attachments: [], webSearch: false };
    const nextConversation = [...chatMessages, userMessage];
    setChatBusy(true);
    setChatError('');
    try {
      const response = await sendAiChat(
        selectedProvider,
        nextConversation.map((m) => ({
          role: m.role,
          content: m.content,
          attachments: [],
          webSearch: false
        }))
      );
      setChatMessages([...nextConversation, { role: 'assistant', content: response.reply, provider: response.provider }]);
      setImageConcept((current) => ({ ...current, subject: '', negativePrompt: '' }));
    } catch (err) {
      setChatError(err.message);
    } finally {
      setChatBusy(false);
    }
  }

  function downloadGeneratedImage(image) {
    if (!image?.imageBase64) {
      return;
    }
    const binary = window.atob(image.imageBase64);
    const bytes = new Uint8Array(binary.length);
    for (let i = 0; i < binary.length; i += 1) {
      bytes[i] = binary.charCodeAt(i);
    }
    const blob = new Blob([bytes], { type: image.mimeType || 'image/png' });
    const objectUrl = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = objectUrl;
    link.download = `nit-ai-generated-${Date.now()}.png`;
    document.body.appendChild(link);
    link.click();
    link.remove();
    window.setTimeout(() => URL.revokeObjectURL(objectUrl), 1000);
  }

  async function submitImageGeneration() {
    const prompt = composeImagePrompt(imageConcept);
    if (!prompt || !chatProvider?.configured) {
      return;
    }
    setImageBusy(true);
    setChatError('');
    try {
      const result = await generateAiImage(selectedProvider, prompt, imageConcept.aspect);
      setGeneratedImage(result);
    } catch (err) {
      setChatError(err.message);
    } finally {
      setImageBusy(false);
    }
  }

  async function submitChat(event) {
    event.preventDefault();
    const prompt = chatInput.trim();
    const provider = providers.find((item) => item.id === selectedProvider);
    if (!prompt && chatAttachments.length === 0) {
      return;
    }
    if (!provider?.configured) {
      setChatError(`${provider?.name || 'The selected AI provider'} is not configured.`);
      return;
    }

    const previousMessages = chatMessages.length >= 20 ? chatMessages.slice(-18) : chatMessages;
    const conversation = [
      ...previousMessages.map(({ role, content, attachments }) => ({ role, content, attachments })),
      {
        role: 'user',
        content: prompt || '',
        attachments: chatAttachments.map((file) => ({
          mimeType: file.type,
          data: file.data
        })),
        webSearch: chatWebSearch
      }
    ];
    setChatBusy(true);
    setChatError('');
    try {
      const result = await sendAiChat(selectedProvider, conversation);
      setChatMessages([
        ...conversation,
        { role: 'assistant', content: result.reply, provider: selectedProvider, webSearch: chatWebSearch }
      ]);
      setChatInput('');
      setChatAttachments([]);
    } catch (err) {
      setChatError(err.message);
    } finally {
      setChatBusy(false);
    }
  }

  async function handleChatFileChange(event) {
    const files = Array.from(event.target.files || []);
    if (files.length === 0) {
      return;
    }
    const maxSize = 5 * 1024 * 1024; // 5 MB
    const allowedTypes = [
      'image/jpeg', 'image/png', 'image/gif', 'image/webp',
      'video/mp4', 'video/webm', 'video/ogg',
      'text/plain', 'application/pdf'
    ];
    const newAttachments = [];
    for (const file of files) {
      if (!allowedTypes.includes(file.type)) {
        setChatError(`Unsupported file type: ${file.type}`);
        continue;
      }
      if (file.size > maxSize) {
        setChatError(`File too large: ${file.name} (max 5 MB)`);
        continue;
      }
      try {
        const dataUrl = await readFileAsDataUrl(file);
        const base64 = dataUrl.split(',')[1];
        newAttachments.push({ name: file.name, type: file.type, size: file.size, data: base64 });
      } catch {
        setChatError(`Failed to read file: ${file.name}`);
      }
    }
    if (newAttachments.length > 0) {
      setChatAttachments((current) => [...current, ...newAttachments]);
    }
    event.target.value = '';
  }

  async function readFileAsDataUrl(file) {
    return new Promise((resolve, reject) => {
      const reader = new FileReader();
      reader.onload = () => resolve(reader.result);
      reader.onerror = reject;
      reader.readAsDataURL(file);
    });
  }

  const activeNavigation = navigationItems.find((item) => item.id === activeTab);
  const chatProvider = providers.find((provider) => provider.id === selectedProvider);
  const pendingCount = messages.filter((item) => item.status === 'PENDING').length;
  const unresolvedCount = outboundActions.length;
  const visibleMessages = messages.filter((message) => inboxFilter === 'ALL' || message.status === inboxFilter);
  const visibleProviders = providers.filter((provider) => providerFilter === 'ALL'
    || (providerFilter === 'CONFIGURED' ? provider.configured : !provider.configured));
  const visibleOutboundActions = outboundActions.filter((action) => outboundFilter === 'ALL' || action.state === outboundFilter);
  const visibleActivities = activities.filter((activity) => activityFilter === 'ALL'
    || (activityFilter === 'SUCCESS' ? activity.outcome === 'SUCCESS' : activity.outcome !== 'SUCCESS'));
  const inboxFilters = [
    { id: 'ALL', label: 'All messages', count: messages.length },
    { id: 'PENDING', label: 'Needs review', count: pendingCount },
    { id: 'APPROVED', label: 'Approved', count: messages.filter((item) => item.status === 'APPROVED').length },
    { id: 'REJECTED', label: 'Rejected', count: messages.filter((item) => item.status === 'REJECTED').length }
  ];

  return (
    <div className="app-shell">
      <a className="skip-link" href="#main-content">Skip to content</a>
      <aside className="sidebar">
        <div className="brand"><BrandLogo /></div>
        <p className="side-label">WORKSPACE</p>
        <nav className="primary-navigation" aria-label="Workspace">
          {navigationItems.map((item) => (
            <button
              className={`nav-item ${activeTab === item.id ? 'active' : ''}`}
              key={item.id}
              type="button"
              aria-current={activeTab === item.id ? 'page' : undefined}
              onClick={() => navigateTab(item.id)}
            >
              <span className="nav-icon" aria-hidden="true">{item.icon}</span>
              <span>{item.label}</span>
              {item.id === 'inbox' && pendingCount > 0 && <b aria-label={`${pendingCount} messages need review`}>{pendingCount}</b>}
              {item.id === 'outbound' && unresolvedCount > 0 && <b aria-label={`${unresolvedCount} unresolved actions`}>{unresolvedCount}</b>}
            </button>
          ))}
        </nav>
        <div className="sidebar-bottom">
          <div className="profile">
            <div className="avatar" aria-hidden="true">{getAvatarInitials(user)}</div>
            <div><strong>{user?.name || user?.nickname || 'Personal workspace'}</strong><small>{user?.isLocalAccount ? user.username : user?.email || 'Local development'}</small></div>
          </div>
        </div>
      </aside>

      <main className="main-content" id="main-content">
        <header className="topbar">
          <div><span className="eyebrow">PERSONAL AI WORKSPACE</span><h1>{activeNavigation?.label || 'Overview'}</h1></div>
          <div className="topbar-actions">
            <ThemeToggle />
            <div className={`backend-pill ${backend === 'UP' ? 'online' : 'offline'}`} role="status"><i /> Backend {backend}</div>
            {logout && <button className="logout-button" type="button" onClick={logout}>Sign out</button>}
          </div>
        </header>

        {error && <div className="error-banner" role="alert">
          {error}
          <button className="text-button" type="button" onClick={() => void refreshWorkspace()}>Retry connection</button>
          <span>Backend health: <code>/api/v1/health</code></span>
        </div>}

        {activeTab === 'dashboard' && (
          <section aria-labelledby="overview-heading">
            <div className="hero-card">
              <div className="hero-copy">
                <span className="hero-tag">YOUR AI, YOUR CONTROL</span>
                <h2 id="overview-heading">One assistant.<br />Multiple AI models.</h2>
                <p>Review AI-generated replies and approve them before anything is sent or called.</p>
                <span className="hero-note">Approval-first · Personal workspace</span>
              </div>
              <div className="hero-orb" aria-hidden="true"><div className="orb-inner">NIT<br /><span>AI</span></div><i className="orbit orbit-one" /><i className="orbit orbit-two" /></div>
            </div>

            <section className="stats-grid" aria-label="Workspace summary">
              <article className="stat-card"><span className="stat-icon purple" aria-hidden="true">✉</span><div><small>Messages loaded</small><strong>{messages.length}</strong></div></article>
              <article className="stat-card"><span className="stat-icon orange" aria-hidden="true">◷</span><div><small>Waiting for approval</small><strong>{pendingCount}</strong></div></article>
              <article className="stat-card"><span className="stat-icon green" aria-hidden="true">✓</span><div><small>Needs operational review</small><strong>{unresolvedCount}</strong></div></article>
            </section>

            <div className="section-heading"><div><span className="eyebrow">WORKSPACE SHORTCUTS</span><h2>What would you like to do?</h2></div></div>
            <section className="shortcut-grid" aria-label="Workspace shortcuts">
              <button type="button" className="shortcut-card" onClick={() => navigateTab('inbox')}><span>✉</span><strong>Review messages</strong><small>{pendingCount} waiting for approval</small><b aria-hidden="true">→</b></button>
              <button type="button" className="shortcut-card" onClick={() => navigateTab('providers')}><span>◈</span><strong>Check AI providers</strong><small>{providers.filter((provider) => provider.configured).length} configured</small><b aria-hidden="true">→</b></button>
              <button type="button" className="shortcut-card" onClick={() => navigateTab('outbound')}><span>↗</span><strong>Resolve outbound actions</strong><small>{unresolvedCount} need attention</small><b aria-hidden="true">→</b></button>
            </section>

            <section className="dashboard-activity">
              <div className="section-heading"><div><span className="eyebrow">LATEST WORKSPACE EVENTS</span><h2>Recent activity</h2></div><button className="text-button" type="button" onClick={() => navigateTab('activity')}>View activity report →</button></div>
              {activityError && <p className="action-feedback" role="alert">{activityError}</p>}
              <ActivityTable activities={activities.slice(0, 5)} />
            </section>
          </section>
        )}

        {activeTab === 'inbox' && (
          <section aria-labelledby="inbox-heading">
            <div className="section-heading page-section-heading"><div><span className="eyebrow">REVIEW BEFORE SENDING</span><h2 id="inbox-heading">Approval inbox</h2></div><span className="demo-label">APPROVAL REQUIRED</span></div>
            <form className="create-message-form" onSubmit={submitMessage}>
              <h3>Add a message to review</h3>
              <div className="create-message-fields">
                <label>Sender
                  <input required maxLength={100} value={newMessage.sender} onChange={(event) => setNewMessage((current) => ({ ...current, sender: event.target.value }))} placeholder="Contact name" />
                </label>
                <label>Channel
                  <input required maxLength={50} value={newMessage.channel} onChange={(event) => setNewMessage((current) => ({ ...current, channel: event.target.value }))} placeholder="WhatsApp, Email, or other" />
                </label>
                <label className="message-input">Incoming message
                  <textarea required maxLength={10000} rows={3} value={newMessage.messageText} onChange={(event) => setNewMessage((current) => ({ ...current, messageText: event.target.value }))} placeholder="Paste the message you want help replying to" />
                  <small>{newMessage.messageText.length}/10,000 characters</small>
                </label>
              </div>
              {feedback.create && <p className="action-feedback" role="alert">{feedback.create}</p>}
              <div className="actions"><button className="approve-button" type="submit" disabled={creatingMessage}>{creatingMessage ? 'Adding…' : 'Add to inbox'}</button></div>
            </form>

            <FilterTabs label="Filter messages" value={inboxFilter} options={inboxFilters} onChange={setInboxFilter} />
            <section className="message-list" aria-label="Messages">
              {visibleMessages.map((message) => (
                <article className="message-card" key={message.id}>
                  <div className="message-top">
                    <div className="sender-avatar" aria-hidden="true">{message.sender.charAt(0)}</div>
                    <div className="sender-info"><strong>{message.sender}</strong><small>{message.channel}</small></div>
                    <span className={`status ${message.status === 'PENDING' ? 'pending' : message.status === 'REJECTED' ? 'rejected' : 'approved'}`}>
                      {message.status === 'PENDING' ? 'Needs review' : message.status}
                    </span>
                  </div>
                  <div className="message-body"><small>INCOMING MESSAGE</small><p>{message.messageText}</p></div>
                  <div className="reply-box"><small>AI SUGGESTED REPLY</small><p>{message.draft || 'Generate a draft with a configured AI provider.'}</p></div>
                  <div className="actions">
                    {message.status !== 'REJECTED' && <button className="generate-button" type="button" disabled={busyActions[message.id]} onClick={() => createDraft(message)}>{busyActions[message.id] ? 'Working...' : 'Generate reply'}</button>}
                    {message.status === 'PENDING' && (
                      <>
                        <button className="reject-button" type="button" disabled={busyActions[message.id]} onClick={() => changeStatus(message, 'REJECTED')}>Reject</button>
                        <button className="approve-button" type="button" disabled={busyActions[message.id] || !message.draft} onClick={() => changeStatus(message, 'APPROVED')}>Approve</button>
                      </>
                    )}
                    {message.status === 'APPROVED' && <button className="reject-button" type="button" disabled={busyActions[message.id]} onClick={() => changeStatus(message, 'PENDING')}>Revoke approval</button>}
                    <button className="reject-button" type="button" disabled={busyActions[message.id]} onClick={() => void removeMessage(message)}>Delete</button>
                  </div>
                  {message.status === 'APPROVED' && (
                    <div className="channel-actions">
                      <label htmlFor={`phone-${message.id}`}>Recipient phone number</label>
                      <input
                        id={`phone-${message.id}`}
                        type="tel"
                        inputMode="tel"
                        autoComplete="tel"
                        pattern="\\+[1-9][0-9]{7,14}"
                        title="Use an international number, such as +14155552671."
                        placeholder="+14155552671"
                        value={phoneNumbers[message.id] || ''}
                        onChange={(event) => setPhoneNumbers((current) => ({ ...current, [message.id]: event.target.value }))}
                      />
                      <small className="phone-hint">Use international format, for example +14155552671.</small>
                      <div className="actions">
                        <button className="approve-button" type="button" disabled={busyActions[message.id] || !channelStatus.whatsappConfigured || !isValidPhoneNumber(phoneNumbers[message.id])} onClick={() => sendMessage(message, 'whatsapp')}>Send WhatsApp</button>
                        <button className="approve-button" type="button" disabled={busyActions[message.id] || !channelStatus.voiceConfigured || !isValidPhoneNumber(phoneNumbers[message.id])} onClick={() => sendMessage(message, 'call')}>Call and read draft</button>
                      </div>
                      {(!channelStatus.whatsappConfigured || !channelStatus.voiceConfigured) && <small className="channel-hint">Configure channel credentials on the backend to enable sending and calling.</small>}
                    </div>
                  )}
                  {feedback[message.id] && <p className="action-feedback" role="status">{feedback[message.id]}</p>}
                  {message.status === 'REJECTED' && <p className="result-note">Rejected. No message was sent and no call was made.</p>}
                </article>
              ))}
              {visibleMessages.length === 0 && <p className="empty-state">{messages.length ? 'No messages match this filter.' : 'No messages yet. Add one above to get started.'}</p>}
            </section>
          </section>
        )}

        {activeTab === 'providers' && (
          <section aria-labelledby="providers-heading">
            <div className="section-heading page-section-heading">
              <div><span className="eyebrow">MODEL CONNECTIONS</span><h2 id="providers-heading">AI providers</h2></div>
              <label className="provider-select">Draft and chat provider
                <select value={selectedProvider} onChange={(event) => setSelectedProvider(event.target.value)}>
                  {providers.map((provider) => <option key={provider.id} value={provider.id}>{provider.name}{provider.configured ? '' : ' (not configured)'}</option>)}
                </select>
              </label>
            </div>
            <p className="section-intro">Provider status reports whether credentials are configured; it does not make a live provider health check.</p>
            {feedback.providers && <div className="error-banner" role="alert">{feedback.providers} <button className="text-button" type="button" onClick={() => void refreshProviders()}>Retry</button></div>}
            <FilterTabs label="Filter AI providers" value={providerFilter} options={[
              { id: 'ALL', label: 'All providers', count: providers.length },
              { id: 'CONFIGURED', label: 'Configured', count: providers.filter((provider) => provider.configured).length },
              { id: 'MISSING', label: 'Needs setup', count: providers.filter((provider) => !provider.configured).length }
            ]} onChange={setProviderFilter} />
            <section className="provider-grid" aria-label="AI provider status">
              {visibleProviders.map((provider) => (
                <article className="provider-card" key={provider.id}>
                  <span className="provider-symbol" aria-hidden="true">{provider.name === 'Claude' ? '✳' : provider.name === 'Gemini' ? '✦' : '◈'}</span>
                  <div><strong>{provider.name}</strong><small>{provider.model}</small></div>
                  <span className={provider.configured ? 'connected' : 'not-connected'}>{provider.configured ? 'Configured' : 'API key missing'}</span>
                </article>
              ))}
              {visibleProviders.length === 0 && <p className="empty-state">Provider status is not available.</p>}
            </section>
            {providers.find((provider) => provider.id === 'nvidia' && !provider.configured) && (
              <div className="provider-help" role="note">
                <strong>NIT AI setup</strong>
                <p>The backend currently has no NIT AI key loaded. Add <code>NVIDIA_API_KEY</code> (from <a className="external-link" href="https://build.nvidia.com/" target="_blank" rel="noopener noreferrer">NVIDIA API catalog</a>) to the protected backend environment file (default: <code>%LOCALAPPDATA%\NIT-AI\.env</code>), then restart the backend. Keep the key out of all <code>VITE_*</code> variables.</p>
              </div>
            )}
            <div className="operational-note"><strong>Credential safety</strong><p>Provider status reports configuration presence only; it does not verify the key or contact the provider. Keys stay in the backend environment and are never returned to this page.</p></div>
            <section className="ai-chat-panel" aria-labelledby="ai-chat-heading">
              <div className="section-heading">
                <div><span className="eyebrow">ASK YOUR SELECTED MODEL</span><h3 id="ai-chat-heading">AI chat</h3></div>
                <button className="text-button" type="button" disabled={chatMessages.length === 0 || chatBusy} onClick={() => {
                  setChatMessages([]);
                  setChatError('');
                }}>Clear chat</button>
              </div>
              <p className="ai-chat-model" role="status">
                {chatProvider
                  ? `${chatProvider.name} · ${chatProvider.model} · ${chatProvider.configured ? 'Configured' : 'API key missing'}`
                  : 'Loading model configuration…'}
              </p>
              <div className="chat-toolbar">
                <div className="chat-mode-tabs" role="group" aria-label="AI studio mode">
                  <button
                    type="button"
                    className={`filter-tab ${chatMode === 'chat' ? 'active' : ''}`}
                    aria-pressed={chatMode === 'chat'}
                    onClick={() => setChatMode('chat')}
                  >
                    Chat
                  </button>
                  <button
                    type="button"
                    className={`filter-tab ${chatMode === 'image' ? 'active' : ''}`}
                    aria-pressed={chatMode === 'image'}
                    onClick={() => setChatMode('image')}
                  >
                    Image prompt studio
                  </button>
                </div>
                <label className="chat-web-search">
                  <input type="checkbox" checked={chatWebSearch} onChange={(event) => setChatWebSearch(event.target.checked)} disabled={chatBusy} />
                  <span>Web search</span>
                </label>
              </div>
              <div className="chat-transcript" ref={chatTranscriptRef} role="log" aria-label="AI chat conversation" aria-live="polite">
                {chatMessages.length === 0 && (
                  <div className="chat-empty-wrap">
                    <p className="empty-state">Ask a question. The conversation stays in this page and is not saved.</p>
                    <div className="chat-quick-prompts" role="group" aria-label="Quick prompts">
                      {[
                        'Summarize my pending messages concisely.',
                        'Draft a polite follow-up for a meeting reschedule.',
                        'Suggest three clear reply options for a client.'
                      ].map((promptText) => (
                        <button
                          key={promptText}
                          type="button"
                          className="quick-prompt-chip"
                          onClick={() => { setChatMode('chat'); setChatInput(promptText); }}
                        >
                          {promptText}
                        </button>
                      ))}
                    </div>
                  </div>
                )}
                {chatMessages.map((message, index) => (
                  <article className={`chat-message ${message.role}`} key={`${message.role}-${index}`}>
                    <div className="chat-message-head">
                      <span className="chat-message-meta">
                        <strong>{message.role === 'assistant' ? providers.find((item) => item.id === message.provider)?.name || 'AI' : 'You'}</strong>
                        {message.webSearch && <span className="chat-web-badge">Web search</span>}
                      </span>
                      {message.role === 'assistant' && (
                        <button
                          type="button"
                          className="text-button chat-copy-button"
                          onClick={() => void copyChatReply(message.content, index)}
                        >
                          {copiedReplyIndex === index ? 'Copied' : 'Copy'}
                        </button>
                      )}
                    </div>
                    <FormattedChatContent content={message.content} />
                    {message.attachments && message.attachments.length > 0 && (
                      <div className="chat-attachments">
                        {message.attachments.map((att, i) => (
                          <div key={i} className="chat-attachment">
                            {att.mimeType.startsWith('image/') && att.data
                              ? <img className="chat-attachment-thumb" src={`data:${att.mimeType};base64,${att.data}`} alt={att.name} />
                              : <span className="attachment-icon">{att.mimeType.startsWith('video/') ? '🎬' : '📎'}</span>}
                            <span className="attachment-name">{att.name}</span>
                          </div>
                        ))}
                      </div>
                    )}
                  </article>
                ))}
                {chatBusy && <p className="chat-thinking" role="status">Waiting for the provider response…</p>}
              </div>
              {chatError && <div className="error-banner" role="alert">{chatError}</div>}
              {chatMode === 'image' ? (
                <form className="image-studio-form" onSubmit={(event) => void submitImageConcept(event)}>
                  <div className="chat-quick-prompts" role="group" aria-label="Image prompt presets">
                    {[
                      { label: 'Product hero', subject: 'Sleek smart assistant device on a warm oak desk', style: 'Editorial photography', aspect: '16:9', lighting: 'Natural golden hour' },
                      { label: 'App icon', subject: 'Minimalist geometric neural monogram emblem', style: 'Minimalist 3D render', aspect: '1:1', lighting: 'Soft studio diffused' },
                      { label: 'Mobile story', subject: 'Modern calm workspace with soft ambient light', style: 'Architectural studio', aspect: '9:16', lighting: 'Crisp daylight' }
                    ].map((preset) => (
                      <button
                        key={preset.label}
                        type="button"
                        className="quick-prompt-chip"
                        onClick={() => setImageConcept((current) => ({
                          ...current,
                          subject: preset.subject,
                          style: preset.style,
                          aspect: preset.aspect,
                          lighting: preset.lighting
                        }))}
                      >
                        {preset.label}
                      </button>
                    ))}
                  </div>
                  <div className="image-studio-fields">
                    <label>
                      Image subject
                      <input
                        value={imageConcept.subject}
                        onChange={(event) => setImageConcept((current) => ({ ...current, subject: event.target.value }))}
                        placeholder="Describe the scene, product, or illustration…"
                        maxLength={500}
                        disabled={chatBusy}
                      />
                    </label>
                    <label>
                      Visual style
                      <select
                        value={imageConcept.style}
                        onChange={(event) => setImageConcept((current) => ({ ...current, style: event.target.value }))}
                        disabled={chatBusy}
                      >
                        <option value="Editorial photography">Editorial photography</option>
                        <option value="Minimalist 3D render">Minimalist 3D render</option>
                        <option value="Clean vector illustration">Clean vector illustration</option>
                        <option value="Architectural studio">Architectural studio</option>
                        <option value="Cinematic concept art">Cinematic concept art</option>
                        <option value="Product studio shot">Product studio shot</option>
                      </select>
                    </label>
                    <label>
                      Aspect ratio
                      <select
                        value={imageConcept.aspect}
                        onChange={(event) => setImageConcept((current) => ({ ...current, aspect: event.target.value }))}
                        disabled={chatBusy}
                      >
                        <option value="1:1">Square (1:1)</option>
                        <option value="16:9">Landscape (16:9)</option>
                        <option value="9:16">Mobile portrait (9:16)</option>
                        <option value="4:5">Social portrait (4:5)</option>
                      </select>
                    </label>
                    <label>
                      Lighting & mood
                      <select
                        value={imageConcept.lighting}
                        onChange={(event) => setImageConcept((current) => ({ ...current, lighting: event.target.value }))}
                        disabled={chatBusy}
                      >
                        <option value="Soft studio diffused">Soft studio diffused</option>
                        <option value="Natural golden hour">Natural golden hour</option>
                        <option value="Crisp daylight">Crisp daylight</option>
                        <option value="Dramatic chiaroscuro">Dramatic chiaroscuro</option>
                        <option value="Neon ambient glow">Neon ambient glow</option>
                      </select>
                    </label>
                    <label className="image-negative-field">
                      Exclude (negative prompt)
                      <input
                        value={imageConcept.negativePrompt}
                        onChange={(event) => setImageConcept((current) => ({ ...current, negativePrompt: event.target.value }))}
                        placeholder="Optional: blurry, watermark, extra text"
                        maxLength={240}
                        disabled={chatBusy}
                      />
                    </label>
                  </div>
                  {composeImagePrompt(imageConcept) && (
                    <div className="image-prompt-preview" role="region" aria-label="Composed image prompt preview">
                      <div className="image-prompt-preview-head">
                        <small>LIVE PROMPT PREVIEW</small>
                        <div className="image-prompt-preview-actions">
                          <button type="button" className="text-button" onClick={() => void copyStudioPrompt()}>
                            {copiedStudioPrompt ? 'Copied prompt' : 'Copy prompt'}
                          </button>
                          <button
                            type="button"
                            className="text-button"
                            onClick={() => {
                              setChatInput(composeImagePrompt(imageConcept));
                              setChatMode('chat');
                            }}
                          >
                            Edit in chat
                          </button>
                        </div>
                      </div>
                      <p>{composeImagePrompt(imageConcept)}</p>
                      <div
                        className="image-visual-card"
                        data-aspect={imageConcept.aspect}
                        style={{ aspectRatio: imageConcept.aspect.replace(':', ' / ') }}
                        aria-label="Visual frame preview"
                      >
                        <span className="image-visual-badge">{imageConcept.aspect} · {imageConcept.style}</span>
                        <strong>{imageConcept.subject.trim()}</strong>
                        <small>{imageConcept.lighting}</small>
                      </div>
                    </div>
                  )}
                  <div className="chat-form-footer">
                    <small>{chatProvider?.configured ? 'Generates a structured visual prompt via your selected configured AI provider.' : 'Configure an AI provider key to refine prompts with AI, or copy the live prompt above.'}</small>
                    <div className="image-studio-submit-actions">
                      <button
                        type="button"
                        className="reject-button"
                        disabled={chatBusy || imageBusy || (!imageConcept.subject && !imageConcept.negativePrompt && !generatedImage)}
                        onClick={() => {
                          setImageConcept({
                            subject: '',
                            style: 'Editorial photography',
                            aspect: '1:1',
                            lighting: 'Soft studio diffused',
                            negativePrompt: ''
                          });
                          setGeneratedImage(null);
                        }}
                      >
                        Reset
                      </button>
                      <button
                        type="button"
                        className="generate-button"
                        disabled={chatBusy || imageBusy || !imageConcept.subject.trim() || !chatProvider?.configured || selectedProvider !== 'nvidia'}
                        onClick={() => void submitImageGeneration()}
                      >
                        {imageBusy ? 'Rendering image…' : 'Generate image'}
                      </button>
                      <button
                        className="chat-send-button"
                        type="submit"
                        disabled={chatBusy || imageBusy || !imageConcept.subject.trim() || !chatProvider?.configured}
                      >
                        {chatBusy ? 'Generating…' : 'Generate image prompt'}
                      </button>
                    </div>
                  </div>
                  {generatedImage && (
                    <div className="generated-image-result" role="region" aria-label="Generated image output">
                      <div className="image-prompt-preview-head">
                        <small>GENERATED IMAGE ({generatedImage.model})</small>
                        <button
                          type="button"
                          className="text-button"
                          onClick={() => downloadGeneratedImage(generatedImage)}
                        >
                          Download image
                        </button>
                      </div>
                      <img
                        className="generated-image-output"
                        src={`data:${generatedImage.mimeType};base64,${generatedImage.imageBase64}`}
                        alt={generatedImage.prompt}
                      />
                    </div>
                  )}
                </form>
              ) : (
                <form className="chat-form" onSubmit={(event) => void submitChat(event)}>
                <label htmlFor="ai-chat-message">Message</label>
                <textarea
                  id="ai-chat-message"
                  value={chatInput}
                  onChange={(event) => setChatInput(event.target.value)}
                  maxLength={10_000}
                  rows={3}
                  placeholder={chatProvider?.configured ? 'Ask the selected model a question…' : 'Configure the selected provider to start chatting.'}
                  disabled={chatBusy}
                />
                <div className="chat-attachments-preview">
                  {chatAttachments.map((file, index) => (
                    <div key={index} className="chat-attachment-preview">
                      <span className="attachment-icon">{file.type.startsWith('image/') ? '🖼️' : file.type.startsWith('video/') ? '🎬' : '📎'}</span>
                      <span className="attachment-name">{file.name}</span>
                      <button type="button" className="text-button" onClick={() => setChatAttachments((current) => current.filter((_, i) => i !== index))}>Remove</button>
                    </div>
                  ))}
                </div>
                <div className="chat-form-footer">
                  <small>Your prompt is sent to the selected provider. Review its data-handling terms before use.</small>
                  <label className="chat-attach-label" style={{ display: 'inline-flex', alignItems: 'center', gap: '6px', cursor: 'pointer' }}>
                    <span>📎 Attach</span>
                    <input
                      id="ai-chat-file"
                      type="file"
                      multiple
                      accept="image/*,video/mp4,video/webm,video/ogg,text/plain,application/pdf"
                      onChange={handleChatFileChange}
                      disabled={chatBusy}
                      style={{ display: 'none' }}
                    />
                  </label>
                  <button className="chat-send-button" type="submit" disabled={chatBusy || (!chatInput.trim() && chatAttachments.length === 0) || !chatProvider?.configured}>
                    {chatBusy ? 'Thinking…' : 'Send message'}
                  </button>
                </div>
                </form>
              )}
            </section>
          </section>
        )}

        {activeTab === 'channels' && (
          <section aria-labelledby="channels-heading">
            <div className="section-heading page-section-heading"><div><span className="eyebrow">OUTBOUND CHANNELS</span><h2 id="channels-heading">Connected channels</h2></div><button className="text-button" type="button" onClick={() => void refreshChannels()}>Refresh status</button></div>
            <p className="section-intro">Outbound actions are available only for approved messages with a draft and a valid recipient.</p>
            {feedback.channels && <div className="error-banner" role="alert">{feedback.channels} <button className="text-button" type="button" onClick={() => void refreshChannels()}>Retry</button></div>}
            <section className="channel-status-grid" aria-label="Outbound channel status">
              <ChannelCard name="Meta WhatsApp" detail="Business Cloud API" configured={channelStatus.whatsappConfigured} symbol="◉" />
              <ChannelCard name="Twilio Voice" detail="Outbound phone calls" configured={channelStatus.voiceConfigured} symbol="☎" />
            </section>
            <section className="additional-integrations" aria-labelledby="additional-integrations-heading">
              <div className="section-heading"><div><span className="eyebrow">INTEGRATION CATALOG</span><h3 id="additional-integrations-heading">Additional services</h3></div><span className="future-label">Not integrated</span></div>
              <p className="section-intro">These are not active channels. No data is sent to these services from this page; each needs its own approved API access and consent flow.</p>
              <div className="integration-grid">
                {additionalIntegrations.map((integration) => (
                  <article className="integration-card" key={integration.name}>
                    <div><strong>{integration.name}</strong><small>{integration.type}</small></div>
                    <span className="not-connected">Not integrated</span>
                    <p>{integration.note}</p>
                  </article>
                ))}
              </div>
            </section>
            <div className="operational-note"><strong>Approval-first sending</strong><p>To send or call, open the approval inbox, generate and review a draft, approve it, and enter the recipient number. Provider secrets are managed by the backend, not this browser. Channel references: <a className="external-link" href="https://developers.facebook.com/docs/whatsapp/cloud-api" target="_blank" rel="noopener noreferrer">Meta WhatsApp Cloud API</a> · <a className="external-link" href="https://console.twilio.com/" target="_blank" rel="noopener noreferrer">Twilio Console</a>.</p><button type="button" className="text-button" onClick={() => navigateTab('inbox')}>Go to approval inbox →</button></div>
          </section>
        )}

        {activeTab === 'outbound' && (
          <section aria-labelledby="outbound-heading">
            <div className="section-heading page-section-heading"><div><span className="eyebrow">DELIVERY OPERATIONS</span><h2 id="outbound-heading">Outbound actions</h2></div><button className="text-button" type="button" onClick={() => void refreshOutboundActions()} disabled={outboundLoading}>{outboundLoading ? 'Refreshing…' : 'Refresh actions'}</button></div>
            <div className="warning-note" role="note"><strong>Check before reconciling</strong><p>Unknown outcomes may already have reached the provider. Verify each action in the Meta or Twilio console before recording a result. Reconciliation never sends or retries an action.</p></div>
            {outboundError && <div className="error-banner" role="alert">{outboundError} <button className="text-button" type="button" onClick={() => void refreshOutboundActions()}>Retry</button></div>}
            {outboundFeedback && <p className="action-feedback" role="status">{outboundFeedback}</p>}
            <FilterTabs label="Filter outbound actions" value={outboundFilter} options={[
              { id: 'ALL', label: 'All unresolved', count: outboundActions.length },
              { id: 'UNKNOWN', label: 'Unknown outcome', count: outboundActions.filter((action) => action.state === 'UNKNOWN').length },
              { id: 'DISPATCHING', label: 'Dispatching', count: outboundActions.filter((action) => action.state === 'DISPATCHING').length }
            ]} onChange={setOutboundFilter} />
            {outboundLoading && <p className="empty-state" role="status">Loading unresolved actions…</p>}
            {!outboundLoading && (
              <section className="outbound-list" aria-label="Unresolved outbound actions">
                {visibleOutboundActions.map((action) => {
                  const values = reconciliation[action.actionId] || { outcome: '', providerReference: '', confirmed: false };
                  const lastUpdated = new Date(action.updatedAt || action.createdAt);
                  const canReconcile = action.state === 'UNKNOWN'
                    || (action.state === 'DISPATCHING' && Date.now() - lastUpdated.getTime() >= 120000);
                  const message = messages.find((item) => item.id === action.messageId);
                  return (
                    <article className="outbound-card" key={action.actionId}>
                      <div className="outbound-card-heading">
                        <div><span className="eyebrow">ACTION #{action.actionId}</span><h3>{action.channel === 'VOICE' ? 'Voice call' : 'WhatsApp message'}</h3></div>
                        <span className={`status ${action.state === 'UNKNOWN' ? 'rejected' : 'pending'}`}>{action.state}</span>
                      </div>
                      <dl className="action-details">
                        <div><dt>Message</dt><dd>#{action.messageId}{message ? ` · ${message.sender}` : ''}</dd></div>
                        <div><dt>Last updated</dt><dd>{formatDate(action.updatedAt || action.createdAt)}</dd></div>
                        <div><dt>Failure code</dt><dd>{action.failureCode || '—'}</dd></div>
                      </dl>
                      {!canReconcile && <p className="channel-hint">This action may still be dispatching. Reconciliation is available two minutes after its last update.</p>}
                      <form className="reconciliation-form" onSubmit={(event) => void submitReconciliation(event, action)}>
                        <label htmlFor={`outcome-${action.actionId}`}>Verified provider outcome
                          <select id={`outcome-${action.actionId}`} value={values.outcome} onChange={(event) => updateReconciliation(action.actionId, { outcome: event.target.value })} disabled={!canReconcile}>
                            <option value="">Select a confirmed result</option>
                            <option value="SUCCEEDED">Provider completed the action</option>
                            <option value="FAILED">Provider did not complete the action</option>
                          </select>
                        </label>
                        <label htmlFor={`provider-reference-${action.actionId}`}>Provider reference <span>(optional)</span>
                          <input id={`provider-reference-${action.actionId}`} maxLength={255} value={values.providerReference} onChange={(event) => updateReconciliation(action.actionId, { providerReference: event.target.value })} disabled={!canReconcile} />
                        </label>
                        <label className="confirmation-check">
                          <input type="checkbox" checked={values.confirmed} onChange={(event) => updateReconciliation(action.actionId, { confirmed: event.target.checked })} disabled={!canReconcile} />
                          I checked the provider console and confirmed this result.
                        </label>
                        <button className="approve-button" type="submit" disabled={!canReconcile || !values.outcome || !values.confirmed || busyActions[`outbound-${action.actionId}`]}>
                          {busyActions[`outbound-${action.actionId}`] ? 'Recording…' : 'Record verified outcome'}
                        </button>
                      </form>
                    </article>
                  );
                })}
                {visibleOutboundActions.length === 0 && <p className="empty-state">{outboundActions.length ? 'No unresolved actions match this filter.' : 'No unresolved outbound actions. New or interrupted actions will appear here.'}</p>}
              </section>
            )}
          </section>
        )}

        {activeTab === 'activity' && (
          <section aria-labelledby="activity-heading">
            <div className="section-heading page-section-heading"><div><span className="eyebrow">AUDIT AND OPERATIONS</span><h2 id="activity-heading">Activity report</h2></div><button className="text-button" type="button" onClick={() => void refreshActivity()}>Refresh report</button></div>
            <p className="section-intro">Recent workspace events are shown without message content, recipient numbers, credentials, or provider response bodies.</p>
            {activityError && <div className="error-banner" role="alert">{activityError} <button className="text-button" type="button" onClick={() => void refreshActivity()}>Retry</button></div>}
            <FilterTabs label="Filter activity outcomes" value={activityFilter} options={[
              { id: 'ALL', label: 'All outcomes', count: activities.length },
              { id: 'SUCCESS', label: 'Successful', count: activities.filter((activity) => activity.outcome === 'SUCCESS').length },
              { id: 'FAILURE', label: 'Needs attention', count: activities.filter((activity) => activity.outcome !== 'SUCCESS').length }
            ]} onChange={setActivityFilter} />
            <ActivityTable activities={visibleActivities} />
          </section>
        )}

        {activeTab === 'profile' && (
          <section aria-labelledby="profile-heading">
            <div className="section-heading page-section-heading"><div><span className="eyebrow">ACCOUNT SETTINGS</span><h2 id="profile-heading">Profile & account</h2></div></div>
            <section className="profile-summary" aria-label="Account profile">
              <div className="profile-avatar-large">
                <span aria-hidden="true">{getAvatarInitials(user)}</span>
              </div>
              <div className="profile-summary-copy">
                <span className={`account-state ${user ? 'authenticated' : 'local'}`}>{user ? (user.isLocalAccount ? 'Local account' : 'Authenticated account') : 'Local development session'}</span>
                <h3>{user?.name || user?.nickname || (user ? 'NIT AI user' : 'Personal workspace')}</h3>
                <p>{user?.isLocalAccount ? `@${user.username}` : user?.email || (user ? 'No email address was provided by the identity provider.' : 'Authentication is enabled only for this loopback-only local profile.')}</p>
              </div>
              {logout && <button className="reject-button profile-signout" type="button" onClick={logout}>Sign out</button>}
            </section>
            <section className="profile-details" aria-label="Profile details">
              <h3>Account details</h3>
              <dl className="profile-detail-list">
                <div><dt>Email verification</dt><dd>{user?.isLocalAccount ? 'Not verified in local mode' : user?.email_verified === true ? 'Verified' : user ? 'Not verified' : 'Not applicable in local mode'}</dd></div>
                <div><dt>Sign-in method</dt><dd>{user?.isLocalAccount ? 'Local account credentials' : user ? identityProviderName(user.sub) : 'Loopback local profile'}</dd></div>
                <div><dt>Profile source</dt><dd>{user?.isLocalAccount ? 'Local database account' : user ? 'Auth0 user profile' : 'Local workspace configuration'}</dd></div>
              </dl>
              <p className="section-intro">{user?.isLocalAccount
                ? 'This local account is limited to loopback and is not available in hosted profiles. Use Auth0 for hosted sign-in.'
                : user
                ? 'Profile details are read from your identity provider. Update personal details or passwords there; NIT AI does not store a separate password.'
                : 'To enable public sign-in, configure the Auth0 tenant and SPA settings. Local development remains unauthenticated and restricted to this computer.'}</p>
            </section>
          </section>
        )}

        <footer className="workspace-footer">
          <div className="workspace-footer-brand">
            <BrandLogo compact />
            <span>Personal AI · Approval-first workspace</span>
          </div>
          <nav className="workspace-footer-links" aria-label="Footer navigation">
            <a href="#dashboard">Overview</a>
            <a href="#inbox">Approval inbox</a>
            <a href="#providers">AI providers</a>
            <a href="#channels">Channels</a>
          </nav>
          <span>Sending and calls require message approval and a valid recipient number.</span>
        </footer>
      </main>
    </div>
  );
}

function FilterTabs({ label, value, options, onChange }) {
  return (
    <div className="filter-tabs" role="group" aria-label={label}>
      {options.map((option) => (
        <button
          aria-pressed={value === option.id}
          className={value === option.id ? 'filter-tab active' : 'filter-tab'}
          key={option.id}
          onClick={() => onChange(option.id)}
          type="button"
        >
          {option.label}<span>{option.count}</span>
        </button>
      ))}
    </div>
  );
}

function ActivityTable({ activities }) {
  return (
    <div className="activity-table-wrap">
      <table className="activity-table" aria-label="Recent activity report">
        <thead><tr><th>Time</th><th>Message</th><th>Activity</th><th>Outcome</th><th>Request ID</th></tr></thead>
        <tbody>
          {activities.map((activity) => (
            <tr key={activity.id}>
              <td>{formatDate(activity.createdAt)}</td>
              <td>{activity.messageId ? `#${activity.messageId}` : '—'}</td>
              <td>{activity.eventType.replaceAll('_', ' ').toLowerCase()}</td>
              <td><span className={`activity-outcome ${activity.outcome.toLowerCase()}`}>{activity.outcome}</span></td>
              <td><code title={activity.correlationId || ''}>{activity.correlationId?.slice(0, 8) || '—'}</code></td>
            </tr>
          ))}
          {activities.length === 0 && <tr><td className="activity-empty" colSpan="5">No activity recorded yet.</td></tr>}
        </tbody>
      </table>
    </div>
  );
}

function ChannelCard({ name, detail, configured, symbol }) {
  return (
    <article className="provider-card">
      <span className="provider-symbol" aria-hidden="true">{symbol}</span>
      <div><strong>{name}</strong><small>{detail}</small></div>
      <span className={configured ? 'connected' : 'not-connected'}>{configured ? 'Configured' : 'Not configured'}</span>
    </article>
  );
}

function isValidPhoneNumber(phoneNumber) {
  return /^\+[1-9]\d{7,14}$/.test(phoneNumber || '');
}

function formatDate(value) {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? '—' : date.toLocaleString();
}

function getAvatarInitials(user) {
  const name = user?.name || user?.nickname || user?.email || 'N';
  return name.trim().charAt(0).toUpperCase() || 'N';
}

function identityProviderName(subject = '') {
  const provider = subject.split('|', 1)[0];
  const names = {
    'google-oauth2': 'Google',
    windowslive: 'Microsoft',
    linkedin: 'LinkedIn',
    github: 'GitHub',
    facebook: 'Facebook',
    auth0: 'Email or username'
  };
  return names[provider] || 'Auth0';
}

function FormattedChatContent({ content }) {
  const lines = String(content || '').split('\n');
  const blocks = [];
  let listItems = [];

  const flushList = () => {
    if (listItems.length > 0) {
      blocks.push({ type: 'list', items: listItems });
      listItems = [];
    }
  };

  for (const rawLine of lines) {
    const trimmed = rawLine.trim();
    if (!trimmed) {
      flushList();
      continue;
    }
    const bulletMatch = trimmed.match(/^[-*•]\s+(.*)$/);
    if (bulletMatch) {
      listItems.push(bulletMatch[1]);
    } else {
      flushList();
      blocks.push({ type: 'paragraph', text: trimmed });
    }
  }
  flushList();

  const renderInline = (text) =>
    text.split(/(`[^`]+`)/g).map((part, idx) =>
      part.startsWith('`') && part.endsWith('`') && part.length > 2
        ? <code key={idx}>{part.slice(1, -1)}</code>
        : part
    );

  return (
    <div className="chat-formatted-body">
      {blocks.map((block, index) =>
        block.type === 'list' ? (
          <ul key={index}>
            {block.items.map((item, itemIdx) => (
              <li key={itemIdx}>{renderInline(item)}</li>
            ))}
          </ul>
        ) : (
          <p key={index}>{renderInline(block.text)}</p>
        )
      )}
    </div>
  );
}

export default App;
