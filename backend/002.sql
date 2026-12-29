CREATE TABLE Messages (
 id INTEGER PRIMARY KEY AUTOINCREMENT,
 senderId INTEGER NOT NULL REFERENCES Users,
 receiverId INTEGER NOT NULL REFERENCES Users CHECK(receiverId<>senderId),
 productId INTEGER REFERENCES Products,
 content TEXT NOT NULL CHECK(length(trim(content))>0 AND length(content)<=1000),
 createdAt TEXT NOT NULL,
 readAt TEXT
) STRICT;

CREATE INDEX messagePair ON Messages(senderId,receiverId,createdAt);
CREATE INDEX messageUnread ON Messages(receiverId,readAt);
CREATE INDEX messageProduct ON Messages(productId);

CREATE TRIGGER requireChatShopInsert BEFORE INSERT ON Messages
WHEN (SELECT shopName FROM Users WHERE id=NEW.senderId) IS NULL
 AND (SELECT shopName FROM Users WHERE id=NEW.receiverId) IS NULL
BEGIN SELECT RAISE(ABORT,'Cuộc trò chuyện phải có ít nhất một cửa hàng'); END;

CREATE TRIGGER requireChatShopUpdate BEFORE UPDATE OF senderId,receiverId ON Messages
WHEN (SELECT shopName FROM Users WHERE id=NEW.senderId) IS NULL
 AND (SELECT shopName FROM Users WHERE id=NEW.receiverId) IS NULL
BEGIN SELECT RAISE(ABORT,'Cuộc trò chuyện phải có ít nhất một cửa hàng'); END;
