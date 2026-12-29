const { check, fields } = require('./validation')

function positiveInt(value, label = 'Mã') {
  check(Number.isSafeInteger(value) && value > 0, label + ' không hợp lệ.')
  return value
}

function paramInt(value, max = Number.MAX_SAFE_INTEGER) {
  check(typeof value === 'string' && /^[1-9]\d*$/.test(value) && Number(value) <= max, 'Tham số không hợp lệ.')
  return Number(value)
}

function cleanContent(value) {
  check(typeof value === 'string', 'Nội dung tin nhắn không hợp lệ.')
  const clean = value.replace(/\r\n?/g, '\n').replace(/\t/g, ' ').trim()
  check(clean.length > 0, 'Nội dung tin nhắn không được để trống.')
  check(!/[\x00-\x09\x0b-\x1f\x7f]/.test(clean), 'Nội dung tin nhắn chứa ký tự không hợp lệ.')
  check(clean.length <= 1000, 'Nội dung tin nhắn tối đa 1000 ký tự.')
  return clean
}

function allowedQuery(query, keys) {
  check(Object.keys(query).every(k => keys.includes(k)), 'Tham số truy vấn không hợp lệ.')
}

function formatPartner(row) {
  const isShop = row.shopName !== null && row.shopName !== undefined
  return {
    id: row.id,
    name: isShop ? row.shopName : row.fullName,
    avatarUrl: isShop ? (row.shopLogoUrl || row.avatarUrl || null) : (row.avatarUrl || null),
    isShop
  }
}

module.exports = function messages(app, db, authorize) {
  const userById = db.prepare('SELECT id,fullName,avatarUrl,shopName,shopLogoUrl FROM Users WHERE id=?')
  const productById = db.prepare('SELECT id,name,imageUrl,price,categoryName,sellerId FROM Products WHERE id=?')
  const messageById = db.prepare(`SELECT m.id,m.senderId,m.receiverId,m.productId,p.name AS productName,
    m.content,m.createdAt,m.readAt
    FROM Messages m LEFT JOIN Products p ON p.id=m.productId WHERE m.id=?`)
  const insertMessage = db.prepare(`INSERT INTO Messages(senderId,receiverId,productId,content,createdAt)
    VALUES(?,?,?,?,?)`)
  const unreadTotal = db.prepare('SELECT COUNT(*) AS unread FROM Messages WHERE receiverId=? AND readAt IS NULL')
  const markRead = db.prepare('UPDATE Messages SET readAt=? WHERE senderId=? AND receiverId=? AND readAt IS NULL')

  const latestThread = db.prepare(`SELECT m.id,m.senderId,m.receiverId,m.productId,p.name AS productName,
    m.content,m.createdAt,m.readAt
    FROM Messages m LEFT JOIN Products p ON p.id=m.productId
    WHERE (m.senderId=? AND m.receiverId=?) OR (m.senderId=? AND m.receiverId=?)
    ORDER BY m.id DESC LIMIT ?`)
  const olderThread = db.prepare(`SELECT m.id,m.senderId,m.receiverId,m.productId,p.name AS productName,
    m.content,m.createdAt,m.readAt
    FROM Messages m LEFT JOIN Products p ON p.id=m.productId
    WHERE ((m.senderId=? AND m.receiverId=?) OR (m.senderId=? AND m.receiverId=?)) AND m.id<?
    ORDER BY m.id DESC LIMIT ?`)
  const newerThread = db.prepare(`SELECT m.id,m.senderId,m.receiverId,m.productId,p.name AS productName,
    m.content,m.createdAt,m.readAt
    FROM Messages m LEFT JOIN Products p ON p.id=m.productId
    WHERE ((m.senderId=? AND m.receiverId=?) OR (m.senderId=? AND m.receiverId=?)) AND m.id>?
    ORDER BY m.id ASC LIMIT ?`)
  const latestThreadProduct = db.prepare(`SELECT p.id,p.name,p.imageUrl,p.price,p.categoryName,p.sellerId
    FROM Messages m JOIN Products p ON p.id=m.productId
    WHERE ((m.senderId=? AND m.receiverId=?) OR (m.senderId=? AND m.receiverId=?)) AND m.productId IS NOT NULL
    ORDER BY m.id DESC LIMIT 1`)

  const conversationList = db.prepare(`WITH Partners AS (
      SELECT CASE WHEN senderId=@me THEN receiverId ELSE senderId END AS partnerId,
             SUM(CASE WHEN receiverId=@me AND readAt IS NULL THEN 1 ELSE 0 END) AS unreadCount
      FROM Messages
      WHERE senderId=@me OR receiverId=@me
      GROUP BY partnerId
    )
    SELECT c.partnerId,
           COALESCE(u.shopName, u.fullName) AS partnerName,
           CASE WHEN u.shopName IS NOT NULL THEN COALESCE(u.shopLogoUrl, u.avatarUrl) ELSE u.avatarUrl END AS partnerAvatar,
           CASE WHEN u.shopName IS NOT NULL THEN 1 ELSE 0 END AS partnerIsShop,
           c.unreadCount,
           m.id AS lastMessageId,
           m.senderId AS lastSenderId,
           m.content AS lastMessage,
           m.createdAt AS lastMessageAt,
           tp.id AS productId,
           tp.name AS productName
    FROM Partners c
    JOIN Users u ON u.id=c.partnerId
    JOIN Messages m ON m.id=(
      SELECT id FROM Messages
      WHERE (senderId=@me AND receiverId=c.partnerId) OR (senderId=c.partnerId AND receiverId=@me)
      ORDER BY createdAt DESC, id DESC LIMIT 1
    )
    LEFT JOIN Products tp ON tp.id=(
      SELECT productId FROM Messages
      WHERE ((senderId=@me AND receiverId=c.partnerId) OR (senderId=c.partnerId AND receiverId=@me))
        AND productId IS NOT NULL
      ORDER BY id DESC LIMIT 1
    )
    ORDER BY m.createdAt DESC, m.id DESC`)

  const latestIncomingId = db.prepare('SELECT COALESCE(MAX(id),0) AS latestId FROM Messages WHERE receiverId=?')
  const pendingIncoming = db.prepare(`SELECT m.id,m.senderId,m.productId,p.name AS productName,
    m.content,m.createdAt,
    COALESCE(u.shopName, u.fullName) AS senderName,
    CASE WHEN u.shopName IS NOT NULL THEN COALESCE(u.shopLogoUrl, u.avatarUrl) ELSE u.avatarUrl END AS senderAvatar
    FROM Messages m
    JOIN Users u ON u.id=m.senderId
    LEFT JOIN Products p ON p.id=m.productId
    WHERE m.receiverId=? AND m.readAt IS NULL AND m.id>?
    ORDER BY m.id ASC LIMIT 51`)

  function verifyPair(userId, partnerId, notFoundMsg) {
    check(partnerId !== userId, 'Không thể nhắn tin cho chính mình.', 400)
    const me = userById.get(userId)
    const peer = userById.get(partnerId)
    check(peer, notFoundMsg, 404)
    check(Boolean(me.shopName || peer.shopName), 'Cuộc trò chuyện chỉ áp dụng giữa người mua và cửa hàng.', 403)
    return { me, peer }
  }

  function mapMessage(row, meId) {
    return {
      id: row.id,
      senderId: row.senderId,
      receiverId: row.receiverId,
      productId: row.productId ?? null,
      productName: row.productName ?? null,
      content: row.content,
      createdAt: row.createdAt,
      readAt: row.readAt ?? null,
      mine: row.senderId === meId
    }
  }

  const sendTx = db.transaction((userId, body) => {
    fields(body, ['receiverId', 'content', 'productId'])
    const receiverId = positiveInt(body.receiverId, 'Người nhận')
    verifyPair(userId, receiverId, 'Không tìm thấy người nhận.')
    const content = cleanContent(body.content)
    let productId = null
    if (body.productId !== undefined && body.productId !== null) {
      productId = positiveInt(body.productId, 'Sản phẩm')
      check(productById.get(productId), 'Không tìm thấy sản phẩm.', 404)
    }
    const now = new Date().toISOString()
    const id = insertMessage.run(userId, receiverId, productId, content, now).lastInsertRowid
    return mapMessage(messageById.get(id), userId)
  })

  const threadTx = db.transaction((userId, partnerId, query) => {
    allowedQuery(query, ['before', 'after', 'limit', 'productId'])
    check(!(query.before !== undefined && query.after !== undefined), 'Tham số phân trang không hợp lệ.')
    const { peer } = verifyPair(userId, partnerId, 'Không tìm thấy người dùng.')
    const limit = query.limit === undefined ? (query.after !== undefined ? 50 : 20) : paramInt(query.limit, 50)
    let requestedProduct = null
    if (query.productId !== undefined) {
      requestedProduct = productById.get(paramInt(query.productId))
      check(requestedProduct, 'Không tìm thấy sản phẩm.', 404)
    }
    const now = new Date().toISOString()
    markRead.run(now, partnerId, userId)
    let rows
    let hasMore = false
    if (query.after !== undefined) {
      const after = query.after === '0' ? 0 : paramInt(query.after)
      const fetched = newerThread.all(userId, partnerId, partnerId, userId, after, limit + 1)
      hasMore = fetched.length > limit
      rows = fetched.slice(0, limit)
    } else if (query.before !== undefined) {
      const before = paramInt(query.before)
      const fetched = olderThread.all(userId, partnerId, partnerId, userId, before, limit + 1)
      hasMore = fetched.length > limit
      rows = fetched.slice(0, limit).reverse()
    } else {
      const fetched = latestThread.all(userId, partnerId, partnerId, userId, limit + 1)
      hasMore = fetched.length > limit
      rows = fetched.slice(0, limit).reverse()
    }
    const contextProduct = requestedProduct || latestThreadProduct.get(userId, partnerId, partnerId, userId) || null
    return {
      partner: formatPartner(peer),
      product: contextProduct ? {
        id: contextProduct.id,
        name: contextProduct.name,
        imageUrl: contextProduct.imageUrl,
        price: contextProduct.price,
        categoryName: contextProduct.categoryName
      } : null,
      hasMore,
      items: rows.map(r => mapMessage(r, userId))
    }
  })

  app.use('/messages', authorize)

  app.post('/messages', (req, res) => {
    res.status(201).json(sendTx.immediate(req.userId, req.body))
  })

  app.get('/messages/conversations', (req, res) => {
    allowedQuery(req.query, [])
    const rows = conversationList.all({ me: req.userId }).map(row => ({
      partnerId: row.partnerId,
      partnerName: row.partnerName,
      partnerAvatar: row.partnerAvatar ?? null,
      partnerIsShop: Boolean(row.partnerIsShop),
      unreadCount: row.unreadCount,
      lastMessageId: row.lastMessageId,
      lastSenderId: row.lastSenderId,
      lastMessage: row.lastMessage,
      lastMessageAt: row.lastMessageAt,
      productId: row.productId ?? null,
      productName: row.productName ?? null
    }))
    res.json(rows)
  })

  app.get('/messages/unread-count', (req, res) => {
    allowedQuery(req.query, [])
    res.json(unreadTotal.get(req.userId))
  })

  app.get('/messages/pending', (req, res) => {
    allowedQuery(req.query, ['after'])
    const afterRaw = req.query.after ?? '0'
    const after = afterRaw === '0' ? 0 : paramInt(afterRaw)
    const items = pendingIncoming.all(req.userId, after)
    res.json({
      ...latestIncomingId.get(req.userId),
      hasMore: items.length > 50,
      items: items.slice(0, 50)
    })
  })

  app.get('/messages/with/:userId', (req, res) => {
    const partnerId = paramInt(req.params.userId)
    res.json(threadTx.immediate(req.userId, partnerId, req.query))
  })

  app.get('/messages/:id', (req, res) => {
    allowedQuery(req.query, [])
    const id = paramInt(req.params.id)
    const row = messageById.get(id)
    check(row, 'Không tìm thấy tin nhắn.', 404)
    check(row.senderId === req.userId || row.receiverId === req.userId, 'Bạn không có quyền xem tin nhắn này.', 403)
    res.json(mapMessage(row, req.userId))
  })
}
