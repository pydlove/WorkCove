import { defineStore } from 'pinia'

import {
  deleteMailAccount,
  deleteMail,
  createMailFolder,
  getMailOperationStatus,
  getMailMessage,
  listMailAccounts,
  listMailContacts,
  listMailFolders,
  listMailInbox,
  markAllMailRead,
  moveMail,
  replyMail,
  saveMailAccount,
  saveMailContact,
  sendMail,
  setMailStarred,
  setMailReadState,
  syncMail,
} from '@/api/mail'
import type {
  MailAccount,
  MailAccountInput,
  MailContact,
  MailContactInput,
  MailFolder,
  MailMessageDetail,
  MailMessageSummary,
  MailOutgoingInput,
  MailRecipientInput,
} from '@/types/mail'

function detailPreview(
  content: string,
  html: boolean,
  attachmentCount: number,
) {
  const value = (html ? content.replace(/<[^>]+>/g, ' ') : content)
    .replace(/\s+/g, ' ')
    .trim()
  if (value) return value.slice(0, 180)
  return attachmentCount > 0
    ? `包含 ${attachmentCount} 个附件`
    : '无正文'
}

function detailHasContent(message: MailMessageDetail) {
  return Boolean(message.content.trim()) || message.attachments.length > 0
}

function wait(milliseconds: number) {
  return new Promise((resolve) => window.setTimeout(resolve, milliseconds))
}

export const useMailStore = defineStore('mail', {
  state: () => ({
    ownerEmail: '',
    workspaceId: '',
    accounts: [] as MailAccount[],
    contacts: [] as MailContact[],
    contactsAccountId: 0,
    activeAccountId: 0,
    folders: [] as MailFolder[],
    activeFolderPath: 'INBOX',
    messages: [] as MailMessageSummary[],
    messagePage: 1,
    messagePageSize: 40,
    messageTotal: 0,
    activeMessage: null as MailMessageDetail | null,
    loadingAccounts: false,
    loadingFolders: false,
    loadingInbox: false,
    loadingMessage: false,
    loadingContacts: false,
    syncing: false,
    sending: false,
    error: '',
    messageError: '',
    contactError: '',
    accountsSequence: 0,
    foldersSequence: 0,
    inboxSequence: 0,
    messageSequence: 0,
    contactsSequence: 0,
  }),
  getters: {
    activeAccount(state) {
      return (
        state.accounts.find(
          (account) => account.id === state.activeAccountId,
        ) ?? null
      )
    },
    unreadCount(state) {
      return state.messages.filter((message) => message.unread).length
    },
    activeFolder(state) {
      return (
        state.folders.find(
          (folder) => folder.path === state.activeFolderPath,
        ) ?? null
      )
    },
    messagePageCount(state) {
      return Math.max(
        1,
        Math.ceil(state.messageTotal / state.messagePageSize),
      )
    },
  },
  actions: {
    async load(email: string, workspaceId: string, force = false) {
      const normalizedEmail =
        email.trim().toLocaleLowerCase('en-US')
      if (!normalizedEmail || !workspaceId) {
        this.clear()
        return
      }
      if (
        !force &&
        this.ownerEmail === normalizedEmail &&
        this.workspaceId === workspaceId
      ) {
        return
      }

      const ownerChanged = this.ownerEmail !== normalizedEmail
      const workspaceChanged = this.workspaceId !== workspaceId
      this.ownerEmail = normalizedEmail
      this.workspaceId = workspaceId
      if (ownerChanged || workspaceChanged) {
        this.accounts = []
        this.contacts = []
        this.contactsAccountId = 0
        this.activeAccountId = 0
        this.folders = []
        this.activeFolderPath = 'INBOX'
        this.messages = []
        this.messagePage = 1
        this.messageTotal = 0
        this.activeMessage = null
        this.accountsSequence += 1
        this.foldersSequence += 1
        this.inboxSequence += 1
        this.messageSequence += 1
        this.contactsSequence += 1
        this.loadingAccounts = false
        this.loadingFolders = false
        this.loadingInbox = false
        this.loadingMessage = false
        this.syncing = false
        this.sending = false
        this.error = ''
        this.messageError = ''
        this.contactError = ''
      }
      await this.refreshAccounts()
    },
    clear() {
      this.ownerEmail = ''
      this.workspaceId = ''
      this.accounts = []
      this.contacts = []
      this.contactsAccountId = 0
      this.activeAccountId = 0
      this.folders = []
      this.activeFolderPath = 'INBOX'
      this.messages = []
      this.messagePage = 1
      this.messageTotal = 0
      this.activeMessage = null
      this.loadingAccounts = false
      this.loadingFolders = false
      this.loadingInbox = false
      this.loadingMessage = false
      this.loadingContacts = false
      this.syncing = false
      this.sending = false
      this.error = ''
      this.messageError = ''
      this.contactError = ''
      this.accountsSequence += 1
      this.foldersSequence += 1
      this.inboxSequence += 1
      this.messageSequence += 1
      this.contactsSequence += 1
    },
    async refreshAccounts() {
      const workspaceId = this.workspaceId
      if (!workspaceId) return
      const sequence = ++this.accountsSequence
      this.loadingAccounts = true
      this.error = ''
      try {
        const accounts = await listMailAccounts(workspaceId)
        if (
          sequence !== this.accountsSequence ||
          this.workspaceId !== workspaceId
        ) {
          return
        }
        this.accounts = accounts
        if (
          !this.accounts.some(
            (account) => account.id === this.activeAccountId,
          )
        ) {
          this.activeAccountId = this.accounts[0]?.id ?? 0
          this.contacts = []
          this.contactsAccountId = 0
          this.contactError = ''
          this.messages = []
          this.messagePage = 1
          this.messageTotal = 0
          this.activeMessage = null
        }
        if (this.activeAccountId) {
          await this.refreshFolders()
          await this.refreshContacts()
        } else {
          this.contacts = []
          this.contactsAccountId = 0
        }
      } catch (error) {
        if (
          sequence !== this.accountsSequence ||
          this.workspaceId !== workspaceId
        ) {
          return
        }
        this.error =
          error instanceof Error ? error.message : '无法读取邮箱账号'
      } finally {
        if (
          sequence === this.accountsSequence &&
          this.workspaceId === workspaceId
        ) {
          this.loadingAccounts = false
        }
      }
    },
    async refreshContacts() {
      const workspaceId = this.workspaceId
      const accountId = this.activeAccountId
      if (!workspaceId || !accountId) return
      const sequence = ++this.contactsSequence
      this.loadingContacts = true
      this.contactError = ''
      try {
        const contacts = await listMailContacts(
          workspaceId,
          accountId,
        )
        if (
          sequence !== this.contactsSequence ||
          this.workspaceId !== workspaceId ||
          this.activeAccountId !== accountId
        ) {
          return
        }
        this.contacts = contacts
        this.contactsAccountId = accountId
      } catch (error) {
        if (
          sequence !== this.contactsSequence ||
          this.workspaceId !== workspaceId ||
          this.activeAccountId !== accountId
        ) {
          return
        }
        this.contactError =
          error instanceof Error ? error.message : '无法读取通讯录'
      } finally {
        if (
          sequence === this.contactsSequence &&
          this.workspaceId === workspaceId &&
          this.activeAccountId === accountId
        ) {
          this.loadingContacts = false
        }
      }
    },
    async saveContact(input: MailContactInput) {
      const saved = await saveMailContact(input)
      if (saved.accountId !== this.activeAccountId) return saved
      const index = this.contacts.findIndex(
        (contact) =>
          contact.address.toLocaleLowerCase('en-US') ===
          saved.address.toLocaleLowerCase('en-US'),
      )
      if (index >= 0) {
        this.contacts.splice(index, 1, saved)
      } else {
        this.contacts.unshift(saved)
      }
      return saved
    },
    async selectAccount(accountId: number) {
      if (accountId === this.activeAccountId) return
      this.activeAccountId = accountId
      this.contacts = []
      this.contactsAccountId = 0
      this.contactError = ''
      this.folders = []
      this.activeFolderPath = 'INBOX'
      this.messages = []
      this.messagePage = 1
      this.messageTotal = 0
      this.activeMessage = null
      this.messageError = ''
      this.loadingInbox = false
      this.loadingMessage = false
      this.loadingContacts = false
      this.syncing = false
      this.sending = false
      await this.refreshFolders()
      await this.refreshContacts()
    },
    async refreshFolders() {
      const workspaceId = this.workspaceId
      const accountId = this.activeAccountId
      if (!accountId || !workspaceId) return
      const sequence = ++this.foldersSequence
      this.loadingFolders = true
      this.error = ''
      try {
        const folders = await listMailFolders({
          workspaceId,
          accountId,
        })
        if (
          sequence !== this.foldersSequence ||
          this.workspaceId !== workspaceId ||
          this.activeAccountId !== accountId
        ) {
          return
        }
        this.folders = folders
        if (
          !folders.some(
            (folder) => folder.path === this.activeFolderPath,
          )
        ) {
          this.activeFolderPath =
            folders.find((folder) => folder.role === 'INBOX')?.path ??
            folders[0]?.path ??
            'INBOX'
          this.messagePage = 1
          this.messageTotal = 0
        }
        await this.refreshInbox()
      } catch (error) {
        if (
          sequence === this.foldersSequence &&
          this.workspaceId === workspaceId &&
          this.activeAccountId === accountId
        ) {
          this.error =
            error instanceof Error ? error.message : '无法读取邮件目录'
        }
      } finally {
        if (
          sequence === this.foldersSequence &&
          this.workspaceId === workspaceId &&
          this.activeAccountId === accountId
        ) {
          this.loadingFolders = false
        }
      }
    },
    async selectFolder(path: string) {
      if (path === this.activeFolderPath) return
      this.activeFolderPath = path
      this.messages = []
      this.messagePage = 1
      this.messageTotal = 0
      this.activeMessage = null
      this.messageError = ''
      await this.refreshInbox()
      const folder = this.folders.find((item) => item.path === path)
      if (
        folder &&
        folder.totalCount > 0 &&
        this.messages.length === 0
      ) {
        void this.syncCurrentFolder()
      }
    },
    async refreshInbox(page?: number) {
      const workspaceId = this.workspaceId
      const accountId = this.activeAccountId
      if (!accountId || !workspaceId) return
      const folderPath = this.activeFolderPath
      const flagged = this.activeFolder?.role === 'FLAGGED'
      const sequence = ++this.inboxSequence
      const targetPage = Math.max(
        1,
        Math.floor(page ?? this.messagePage),
      )
      const offset = (targetPage - 1) * this.messagePageSize
      this.loadingInbox = true
      this.error = ''
      try {
        const response = await listMailInbox({
          workspaceId,
          accountId,
          folder: folderPath,
          flagged,
          limit: this.messagePageSize,
          offset,
        })
        if (
          sequence !== this.inboxSequence ||
          this.workspaceId !== workspaceId ||
          this.activeAccountId !== accountId ||
          this.activeFolderPath !== folderPath
        ) {
          return
        }
        this.messagePage = targetPage
        this.messageTotal = response.total
        this.messages = response.messages
        if (
          this.activeMessage &&
          !response.messages.some(
            (message) =>
              message.uid === this.activeMessage?.uid &&
              message.folderPath === this.activeMessage?.folderPath,
          )
        ) {
          this.activeMessage = null
        }
      } catch (error) {
        if (
          sequence === this.inboxSequence &&
          this.workspaceId === workspaceId &&
          this.activeAccountId === accountId &&
          this.activeFolderPath === folderPath
        ) {
          this.error =
            error instanceof Error ? error.message : '无法读取收件箱'
        }
      } finally {
        if (
          sequence === this.inboxSequence &&
          this.workspaceId === workspaceId &&
          this.activeAccountId === accountId &&
          this.activeFolderPath === folderPath
        ) {
          this.loadingInbox = false
        }
      }
    },
    async syncCurrentFolder() {
      const workspaceId = this.workspaceId
      const accountId = this.activeAccountId
      const folderPath = this.activeFolderPath || 'INBOX'
      const flagged = this.activeFolder?.role === 'FLAGGED'
      if (!accountId || !workspaceId || this.syncing) {
        return null
      }
      this.syncing = true
      this.error = ''
      try {
        const result = await syncMail({
          workspaceId,
          accountId,
          folder: folderPath,
          flagged,
        })
        if (
          this.workspaceId !== workspaceId ||
          this.activeAccountId !== accountId
        ) {
          return result
        }
        for (let attempt = 0; attempt < 80; attempt += 1) {
          await wait(750)
          const status = await getMailOperationStatus({
            workspaceId,
            accountId,
            operationId: result.operationId,
          })
          if (status.status === 'FAILED') {
            this.error = status.error || '邮件同步失败'
            await this.refreshFolders()
            return null
          }
          if (status.status === 'SUCCEEDED') {
            await this.refreshFolders()
            await this.refreshContacts()
            return result
          }
        }
        this.error = '邮件同步任务仍在后台执行，请稍后刷新'
        return null
      } catch (error) {
        const message =
          error instanceof Error ? error.message : '无法同步邮箱'
        if (
          this.workspaceId !== workspaceId ||
          this.activeAccountId !== accountId
        ) {
          return null
        }
        try {
          await this.refreshFolders()
        } catch {
          // Keep the synchronization error visible if cache refresh also fails.
        }
        if (
          this.workspaceId === workspaceId &&
          this.activeAccountId === accountId
        ) {
          this.error = message
        }
        return null
      } finally {
        if (
          this.workspaceId === workspaceId &&
          this.activeAccountId === accountId
        ) {
          this.syncing = false
        }
      }
    },
    async goToMessagePage(page: number) {
      const target = Math.min(
        this.messagePageCount,
        Math.max(1, Math.floor(page)),
      )
      if (target === this.messagePage && this.messages.length > 0) {
        return
      }
      this.messages = []
      this.activeMessage = null
      await this.refreshInbox(target)
    },
    async openMessage(uid: string, folderPath: string) {
      const workspaceId = this.workspaceId
      const accountId = this.activeAccountId
      if (!accountId || !workspaceId) return null
      const summary = this.messages.find(
        (message) =>
          message.uid === uid &&
          message.folderPath === folderPath,
      )
      if (summary) {
        this.activeMessage = {
          folderPath,
          uid,
          messageId: summary.messageId,
          fromName: summary.fromName,
          fromAddress: summary.fromAddress,
          to: [],
          cc: [],
          subject: summary.subject,
          receivedAt: summary.receivedAt,
          content: '',
          html: false,
          starred: summary.starred,
          attachments: [],
        }
      }
      const sequence = ++this.messageSequence
      this.loadingMessage = true
      this.messageError = ''
      try {
        let message = await getMailMessage({
          workspaceId,
          accountId,
          folder: folderPath,
          uid,
        })
        if (
          sequence !== this.messageSequence ||
          this.workspaceId !== workspaceId ||
          this.activeAccountId !== accountId
        ) {
          return null
        }
        this.activeMessage = message
        for (
          let attempt = 0;
          !detailHasContent(message) && attempt < 30;
          attempt += 1
        ) {
          await wait(900)
          if (
            sequence !== this.messageSequence ||
            this.workspaceId !== workspaceId ||
            this.activeAccountId !== accountId
          ) {
            return null
          }
          message = await getMailMessage({
            workspaceId,
            accountId,
            folder: folderPath,
            uid,
          })
          if (detailHasContent(message)) {
            break
          }
        }
        if (!detailHasContent(message)) {
          this.messageError = '邮件正文仍在后台同步，请稍后再试'
          return null
        }
        if (summary?.unread) {
          void this.setReadState(uid, folderPath, true).catch(() => {
            // Reading the message should still succeed if the flag update fails.
          })
        }
        this.activeMessage = message
        void this.refreshContacts()
        this.messages = this.messages.map((item) =>
          item.uid === uid && item.folderPath === folderPath
            ? {
                ...item,
                preview:
                  item.preview ||
                  detailPreview(
                    message.content,
                    message.html,
                    message.attachments.length,
                  ),
              }
            : item,
        )
        return message
      } catch (error) {
        if (
          sequence === this.messageSequence &&
          this.workspaceId === workspaceId &&
          this.activeAccountId === accountId
        ) {
          this.messageError =
            error instanceof Error ? error.message : '无法读取邮件'
        }
        return null
      } finally {
        if (
          sequence === this.messageSequence &&
          this.workspaceId === workspaceId &&
          this.activeAccountId === accountId
        ) {
          this.loadingMessage = false
        }
      }
    },
    async openSearchMessage(input: {
      accountId: number
      folderPath: string
      uid: string
    }) {
      if (this.accounts.length === 0) {
        await this.refreshAccounts()
      }
      if (
        !this.accounts.some(
          (account) => account.id === input.accountId,
        )
      ) {
        throw new Error('邮件所属邮箱账号已不存在')
      }
      if (this.activeAccountId !== input.accountId) {
        await this.selectAccount(input.accountId)
      }
      if (this.activeFolderPath !== input.folderPath) {
        await this.selectFolder(input.folderPath)
      } else if (this.messages.length === 0) {
        await this.refreshInbox()
      }
      const message = await this.openMessage(
        input.uid,
        input.folderPath,
      )
      if (!message) {
        throw new Error(
          this.messageError || '无法打开搜索结果对应的邮件',
        )
      }
      return message
    },
    async sendReply(body: string) {
      const workspaceId = this.workspaceId
      const accountId = this.activeAccountId
      const message = this.activeMessage
      if (!accountId || !message || !workspaceId) {
        throw new Error('请选择需要回复的邮件')
      }
      this.sending = true
      this.messageError = ''
      try {
        await replyMail({
          workspaceId,
          accountId,
          folder: message.folderPath,
          uid: message.uid,
          body,
        })
      } catch (error) {
        if (this.workspaceId === workspaceId) {
          this.messageError =
            error instanceof Error ? error.message : '邮件回复失败'
        }
        throw error
      } finally {
        if (this.workspaceId === workspaceId) {
          this.sending = false
        }
      }
    },
    async saveAccount(input: MailAccountInput) {
      const workspaceId = this.workspaceId
      if (!workspaceId) throw new Error('工作空间尚未初始化')
      const isNewAccount = !input.id
      const account = await saveMailAccount({
        ...input,
        workspaceId,
      })
      if (this.workspaceId !== workspaceId) return account
      this.accounts = [
        account,
        ...this.accounts.filter((item) => item.id !== account.id),
      ]
      this.activeAccountId = account.id
      if (isNewAccount) {
        this.folders = []
        this.activeFolderPath = 'INBOX'
        this.messages = []
        this.messagePage = 1
        this.messageTotal = 0
        this.activeMessage = null
      }
      await this.refreshFolders()
      await this.refreshContacts()
      if (this.workspaceId !== workspaceId) return account
      void this.syncCurrentFolder()
      return account
    },
    async removeAccount(accountId: number) {
      const workspaceId = this.workspaceId
      if (!workspaceId) return
      await deleteMailAccount(accountId, workspaceId)
      if (this.workspaceId !== workspaceId) return
      this.accounts = this.accounts.filter(
        (account) => account.id !== accountId,
      )
      if (this.activeAccountId === accountId) {
        this.activeAccountId = this.accounts[0]?.id ?? 0
        this.contacts = []
        this.contactsAccountId = 0
        this.contactError = ''
        this.messages = []
        this.messagePage = 1
        this.messageTotal = 0
        this.activeMessage = null
        if (this.activeAccountId) {
          await this.refreshFolders()
          await this.refreshContacts()
        }
      }
    },
    async toggleStarred() {
      const message = this.activeMessage
      if (!message) return
      await this.setMessageStarred(message, !message.starred)
    },
    async setMessageStarred(
      message: Pick<MailMessageSummary, 'uid' | 'folderPath' | 'starred'>,
      starred: boolean,
    ) {
      const workspaceId = this.workspaceId
      const accountId = this.activeAccountId
      if (!accountId || !workspaceId) return
      const inboxSequence = this.inboxSequence
      const previousMessages = this.messages
      const previousActiveMessage = this.activeMessage
      if (
        this.activeMessage?.uid === message.uid &&
        this.activeMessage.folderPath === message.folderPath
      ) {
        this.activeMessage = {
          ...this.activeMessage,
          starred,
        }
      }
      this.messages = this.messages
        .map((item) =>
          item.uid === message.uid &&
          item.folderPath === message.folderPath
            ? { ...item, starred }
            : item,
        )
        .filter(
          (item) =>
            this.activeFolder?.role !== 'FLAGGED' || item.starred,
        )
      if (this.activeFolder?.role === 'FLAGGED' && !starred) {
        this.activeMessage = null
      }
      try {
        await setMailStarred({
          workspaceId,
          accountId,
          folder: message.folderPath,
          uid: message.uid,
          starred,
        })
      } catch (error) {
        if (
          this.workspaceId === workspaceId &&
          this.activeAccountId === accountId &&
          this.inboxSequence === inboxSequence
        ) {
          this.messages = previousMessages
          this.activeMessage = previousActiveMessage
        }
        throw error
      }
    },
    async sendMessage(input: {
      to: MailRecipientInput[]
      cc: MailRecipientInput[]
      subject: string
      plainBody: string
      htmlBody: string
      inReplyTo: string
      readReceipt: boolean
    }) {
      if (!this.workspaceId || !this.activeAccountId) {
        throw new Error('请先选择邮箱账号')
      }
      const payload: MailOutgoingInput = {
        workspaceId: this.workspaceId,
        accountId: this.activeAccountId,
        ...input,
      }
      this.sending = true
      this.messageError = ''
      try {
        await sendMail(payload)
      } catch (error) {
        this.messageError =
          error instanceof Error ? error.message : '邮件发送失败'
        throw error
      } finally {
        this.sending = false
      }
    },
    async setReadState(
      uid: string,
      folderPath: string,
      seen: boolean,
    ) {
      if (!this.workspaceId || !this.activeAccountId) return
      const workspaceId = this.workspaceId
      const accountId = this.activeAccountId
      const folderSequence = this.foldersSequence
      const inboxSequence = this.inboxSequence
      const previousMessages = this.messages
      const previousFolders = this.folders
      const current = this.messages.find(
        (message) =>
          message.uid === uid &&
          message.folderPath === folderPath,
      )
      this.messages = this.messages.map((message) =>
        message.uid === uid && message.folderPath === folderPath
          ? { ...message, unread: !seen }
          : message,
      )
      if (current && current.unread !== !seen) {
        this.folders = this.folders.map((folder) =>
          folder.path === folderPath
            ? {
                ...folder,
                unreadCount: Math.max(
                  0,
                  folder.unreadCount + (seen ? -1 : 1),
                ),
              }
            : folder,
        )
      }
      try {
        await setMailReadState({
          workspaceId,
          accountId,
          folder: folderPath,
          uid,
          seen,
        })
      } catch (error) {
        if (
          this.workspaceId === workspaceId &&
          this.activeAccountId === accountId &&
          this.foldersSequence === folderSequence &&
          this.inboxSequence === inboxSequence
        ) {
          this.messages = previousMessages
          this.folders = previousFolders
        }
        throw error
      }
    },
    async markAllRead() {
      if (
        !this.workspaceId ||
        !this.activeAccountId ||
        this.activeFolder?.role === 'FLAGGED'
      ) {
        return
      }
      const workspaceId = this.workspaceId
      const accountId = this.activeAccountId
      const folderPath = this.activeFolderPath
      const folderSequence = this.foldersSequence
      const inboxSequence = this.inboxSequence
      const previousMessages = this.messages
      const previousFolders = this.folders
      this.messages = this.messages.map((message) => ({
        ...message,
        unread: false,
      }))
      this.folders = this.folders.map((folder) =>
        folder.path === folderPath
          ? { ...folder, unreadCount: 0 }
          : folder,
      )
      try {
        await markAllMailRead({
          workspaceId,
          accountId,
          folder: folderPath,
        })
      } catch (error) {
        if (
          this.workspaceId === workspaceId &&
          this.activeAccountId === accountId &&
          this.activeFolderPath === folderPath &&
          this.foldersSequence === folderSequence &&
          this.inboxSequence === inboxSequence
        ) {
          this.messages = previousMessages
          this.folders = previousFolders
        }
        throw error
      }
    },
    async moveMessage(
      message: Pick<
        MailMessageSummary,
        'uid' | 'folderPath' | 'messageId' | 'unread'
      >,
      targetFolder: string,
    ) {
      const workspaceId = this.workspaceId
      const accountId = this.activeAccountId
      if (!workspaceId || !accountId) return
      const folderSequence = this.foldersSequence
      const inboxSequence = this.inboxSequence
      const previousMessages = this.messages
      const previousMessageTotal = this.messageTotal
      const previousFolders = this.folders
      const previousActiveMessage = this.activeMessage
      this.messages = this.messages.filter(
        (item) =>
          item.uid !== message.uid ||
          item.folderPath !== message.folderPath,
      )
      this.messageTotal = Math.max(0, this.messageTotal - 1)
      this.folders = this.folders.map((folder) => {
        if (folder.path === message.folderPath) {
          return {
            ...folder,
            totalCount: Math.max(0, folder.totalCount - 1),
            unreadCount: Math.max(
              0,
              folder.unreadCount - (message.unread ? 1 : 0),
            ),
          }
        }
        if (folder.path === targetFolder) {
          return {
            ...folder,
            totalCount: folder.totalCount + 1,
            unreadCount:
              folder.unreadCount + (message.unread ? 1 : 0),
          }
        }
        return folder
      })
      if (
        this.activeMessage?.uid === message.uid &&
        this.activeMessage.folderPath === message.folderPath
      ) {
        this.activeMessage = null
      }
      try {
        await moveMail({
          workspaceId,
          accountId,
          folder: message.folderPath,
          uid: message.uid,
          messageId: message.messageId,
          targetFolder,
        })
      } catch (error) {
        if (
          this.workspaceId === workspaceId &&
          this.activeAccountId === accountId &&
          this.foldersSequence === folderSequence &&
          this.inboxSequence === inboxSequence
        ) {
          this.messages = previousMessages
          this.messageTotal = previousMessageTotal
          this.folders = previousFolders
          this.activeMessage = previousActiveMessage
        }
        throw error
      }
    },
    async deleteMessage(
      message: Pick<
        MailMessageSummary,
        'uid' | 'folderPath' | 'messageId' | 'unread'
      >,
    ) {
      const workspaceId = this.workspaceId
      const accountId = this.activeAccountId
      if (!workspaceId || !accountId) {
        throw new Error('请先选择邮箱账号')
      }
      const inboxSequence = this.inboxSequence
      const foldersSequence = this.foldersSequence
      const previousMessages = this.messages
      const previousMessageTotal = this.messageTotal
      const previousFolders = this.folders
      const previousActiveMessage = this.activeMessage

      this.messages = this.messages.filter(
        (item) =>
          item.uid !== message.uid ||
          item.folderPath !== message.folderPath,
      )
      this.messageTotal = Math.max(0, this.messageTotal - 1)
      const trashPath = this.folders.find(
        (folder) => folder.role === 'TRASH',
      )?.path
      this.folders = this.folders.map((folder) => {
        if (folder.path === message.folderPath) {
          return {
            ...folder,
            totalCount: Math.max(0, folder.totalCount - 1),
            unreadCount: Math.max(
              0,
              folder.unreadCount - (message.unread ? 1 : 0),
            ),
          }
        }
        if (folder.path === trashPath) {
          return {
            ...folder,
            totalCount: folder.totalCount + 1,
            unreadCount:
              folder.unreadCount + (message.unread ? 1 : 0),
          }
        }
        return folder
      })
      if (
        this.activeMessage?.uid === message.uid &&
        this.activeMessage.folderPath === message.folderPath
      ) {
        this.activeMessage = null
      }

      try {
        await deleteMail({
          workspaceId,
          accountId,
          folder: message.folderPath,
          uid: message.uid,
          messageId: message.messageId,
        })
      } catch (error) {
        if (
          this.workspaceId === workspaceId &&
          this.activeAccountId === accountId &&
          this.inboxSequence === inboxSequence &&
          this.foldersSequence === foldersSequence
        ) {
          this.messages = previousMessages
          this.messageTotal = previousMessageTotal
          this.folders = previousFolders
          this.activeMessage = previousActiveMessage
        }
        throw error
      }
    },
    async createFolder(name: string) {
      const workspaceId = this.workspaceId
      const accountId = this.activeAccountId
      if (!workspaceId || !accountId) {
        throw new Error('请先选择邮箱账号')
      }
      const folder = await createMailFolder({
        workspaceId,
        accountId,
        name: name.trim(),
      })
      if (
        this.workspaceId !== workspaceId ||
        this.activeAccountId !== accountId
      ) {
        return folder
      }
      if (!this.folders.some((item) => item.path === folder.path)) {
        this.folders = [...this.folders, folder]
      }
      await this.selectFolder(folder.path)
      return folder
    },
  },
})
