const bcrypt = require('bcryptjs')
const { randomUUID } = require('node:crypto')

const comments = {
  shoe: {
    5: ['Giày đi êm, đúng cỡ.', 'Form đẹp, mang cả ngày không đau chân.', 'Đúng như hình, đóng gói cẩn thận.'],
    4: ['Giày đẹp, đế hơi cứng lúc mới mang.', 'Chất lượng ổn, giao hơi lâu.'],
    3: ['Dùng được, form hơi chật so với cỡ thường mang.']
  },
  clothes: {
    5: ['Vải mềm, mặc mát.', 'Đường may chắc, vừa người.', 'Màu giống hình, rất ưng.'],
    4: ['Vải ổn, hơi rộng một chút.', 'Đẹp so với giá, giao hơi lâu.'],
    3: ['Tạm được, vải dễ nhăn.']
  },
  other: {
    5: ['Chắc chắn, đội vừa.', 'Đúng mô tả, rất hài lòng.'],
    4: ['Ổn so với giá.'],
    3: ['Bình thường, màu hơi khác hình.']
  }
}
const stars = [5, 4, 5, 5, 4, 3, 5]
const names = ['Nguyễn Thu Hà', 'Trần Minh Khang', 'Lê Ngọc Anh', 'Phạm Quốc Bảo', 'Võ Thanh Trúc', 'Đặng Hoàng Nam', 'Bùi Phương Linh']

module.exports = function seedReviews(db) {
  if (db.prepare("SELECT 1 FROM Users WHERE email='khachmau1@test.com'").get()) {
    names.forEach((name, i) => {
      const email = 'khachmau' + (i + 1) + '@test.com'
      db.prepare('UPDATE Users SET fullName=? WHERE email=? AND fullName=?').run(name, email, 'Khách mẫu ' + (i + 1))
    })
    return
  }
  db.transaction(() => {
    const insert = (sql, ...params) => db.prepare(sql).run(...params).lastInsertRowid
    const ago = days => new Date(Date.now() - days * 86400000).toISOString()
    const password = bcrypt.hashSync(randomUUID(), 10)
    const buyers = Array.from({ length: 7 }, (_, i) => {
      const name = names[i]
      const id = insert('INSERT INTO Users(fullName,email,passwordHash,createdAt) VALUES(?,?,?,?)',
        name, 'khachmau' + (i + 1) + '@test.com', password, ago(200))
      const address = insert('INSERT INTO Addresses(userId,recipientName,recipientPhone,addressText,isDefault) VALUES(?,?,?,?,1)',
        id, name, '090000000' + i, 'Địa chỉ mẫu, TP.HCM')
      return { id, address }
    })
    for (const p of db.prepare('SELECT id,sellerId,categoryName,name,price,sizes FROM Products').all()) {
      const kind = p.categoryName.startsWith('Giày') ? 'shoe' : p.categoryName === 'Phụ kiện' ? 'other' : 'clothes'
      const sizes = p.sizes.split(',')
      const count = 5 + p.id % 3
      for (let i = 0; i < count; i++) {
        const buyer = buyers[(p.id + i) % buyers.length]
        const rating = stars[(p.id + i) % stars.length]
        const list = comments[kind][rating]
        const days = 40 + (p.id * 3 + i * 11) % 90
        const order = insert("INSERT INTO Orders(buyerId,sellerId,addressId,totalAmount,paymentMethod,status,createdAt,completedAt) VALUES(?,?,?,?,'COD','COMPLETED',?,?)",
          buyer.id, p.sellerId, buyer.address, p.price, ago(days + 3), ago(days))
        insert('INSERT INTO OrderItems(orderId,productId,productName,quantity,unitPrice,size,reviewRating,reviewText,reviewedAt) VALUES(?,?,?,1,?,?,?,?,?)',
          order, p.id, p.name, p.price, sizes[(p.id + i) % sizes.length], rating, list[(p.id + i) % list.length], ago(days - 1))
      }
    }
  }).immediate()
}
