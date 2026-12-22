import 'dotenv/config';
import crypto from 'node:crypto';
import express from 'express';
import cors from 'cors';
import helmet from 'helmet';
import { MongoClient, ObjectId } from 'mongodb';

const app = express();
const PORT = Number(process.env.PORT) || 8080;
const MONGODB_URI = process.env.MONGODB_URI || '';
const DB_NAME = process.env.MONGODB_DB_NAME || 'suara_masyarakat_kecil';
const ADMIN_PASSCODE = process.env.ADMIN_PASSCODE || '';
const TOKEN_SECRET = process.env.TOKEN_SECRET || crypto.randomBytes(32).toString('hex');

const ALLOWED_CATEGORIES = new Set([
  'public_space',
  'public_service',
  'transit',
  'residential',
]);
const ALLOWED_SEVERITIES = new Set(['mild', 'moderate', 'severe', 'critical']);
const ALLOWED_STATUSES = new Set([
  'pending',
  'verified',
  'in_progress',
  'resolved',
  'rejected',
]);

let mongoClient = null;
let reportsCollection = null;

async function getReportsCollection() {
  if (reportsCollection) return reportsCollection;
  if (!MONGODB_URI) {
    throw new Error('MONGODB_URI environment variable is not configured');
  }
  mongoClient = new MongoClient(MONGODB_URI, {
    serverSelectionTimeoutMS: 8000,
  });
  await mongoClient.connect();
  const db = mongoClient.db(DB_NAME);
  reportsCollection = db.collection('reports');
  await reportsCollection.createIndex({ createdAt: -1 });
  await reportsCollection.createIndex({ ticketCode: 1 }, { unique: true });
  return reportsCollection;
}

app.use(helmet());
const allowedOrigins = (process.env.CORS_ORIGIN || '')
  .split(',')
  .map((o) => o.trim())
  .filter(Boolean);
app.use(
  cors({
    origin: allowedOrigins.length > 0 ? allowedOrigins : false,
  })
);
app.use(express.json({ limit: '6mb' }));

function asCleanString(value, maxLen = 500) {
  if (typeof value !== 'string') return '';
  return value.trim().slice(0, maxLen);
}

function asCleanPhotoDataUrl(value) {
  if (value === null || value === undefined || value === '') return null;
  if (typeof value !== 'string') return null;
  const trimmed = value.trim();
  if (
    trimmed.startsWith('data:image/jpeg;base64,') ||
    trimmed.startsWith('data:image/png;base64,') ||
    trimmed.startsWith('https://')
  ) {
    return trimmed.slice(0, 4_000_000);
  }
  return null;
}

function signAdminToken(username) {
  const payload = Buffer.from(
    JSON.stringify({
      sub: username,
      role: 'admin',
      exp: Date.now() + 12 * 60 * 60 * 1000,
    })
  ).toString('base64url');
  const sig = crypto
    .createHmac('sha256', TOKEN_SECRET)
    .update(payload)
    .digest('base64url');
  return `${payload}.${sig}`;
}

function verifyAdminToken(token) {
  if (typeof token !== 'string' || !token.includes('.')) return null;
  const [payload, sig] = token.split('.');
  if (!payload || !sig) return null;
  const expected = crypto
    .createHmac('sha256', TOKEN_SECRET)
    .update(payload)
    .digest('base64url');
  const sigBuf = Buffer.from(sig);
  const expBuf = Buffer.from(expected);
  if (sigBuf.length !== expBuf.length) return null;
  if (!crypto.timingSafeEqual(sigBuf, expBuf)) return null;
  try {
    const data = JSON.parse(Buffer.from(payload, 'base64url').toString('utf8'));
    if (!data || data.role !== 'admin' || typeof data.exp !== 'number' || Date.now() > data.exp) {
      return null;
    }
    return data;
  } catch {
    return null;
  }
}

function requireAdmin(req, res, next) {
  const authHeader = req.headers.authorization || '';
  if (!authHeader.startsWith('Bearer ')) {
    return res.status(401).json({ error: 'Admin authorization token required' });
  }
  const token = authHeader.slice('Bearer '.length).trim();
  const decoded = verifyAdminToken(token);
  if (!decoded) {
    return res.status(401).json({ error: 'Invalid or expired admin token' });
  }
  req.admin = decoded;
  return next();
}

function safeTimingEqual(a, b) {
  const bufA = Buffer.from(String(a));
  const bufB = Buffer.from(String(b));
  if (bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

app.get('/api/health', async (_req, res) => {
  try {
    await getReportsCollection();
    await mongoClient.db(DB_NAME).command({ ping: 1 });
    return res.json({
      ok: true,
      database: DB_NAME,
      timestamp: new Date().toISOString(),
    });
  } catch (err) {
    return res.status(503).json({
      ok: false,
      error: 'Database connection unavailable',
    });
  }
});

app.post('/api/admin/login', (req, res) => {
  if (!ADMIN_PASSCODE) {
    return res.status(503).json({
      error: 'ADMIN_PASSCODE is not configured on the server',
    });
  }
  const username = asCleanString(req.body?.username, 64);
  const password = typeof req.body?.password === 'string' ? req.body.password : '';
  if (username.toLowerCase() !== 'admin' || !safeTimingEqual(password, ADMIN_PASSCODE)) {
    return res.status(401).json({ error: 'Invalid admin credentials' });
  }
  const token = signAdminToken('admin');
  return res.json({ token, expiresInHours: 12 });
});

app.get('/api/reports', async (req, res) => {
  try {
    const col = await getReportsCollection();
    const filter = {};

    if (typeof req.query.status === 'string' && ALLOWED_STATUSES.has(req.query.status)) {
      filter.status = req.query.status;
    }
    if (typeof req.query.deviceUid === 'string' && req.query.deviceUid.trim()) {
      filter.deviceUid = req.query.deviceUid.trim().slice(0, 128);
    }

    const docs = await col.find(filter).sort({ createdAt: -1 }).limit(200).toArray();
    return res.json(docs);
  } catch (err) {
    return res.status(500).json({ error: 'Failed to fetch reports' });
  }
});

app.post('/api/reports', async (req, res) => {
  try {
    const body = req.body || {};
    const placeName = asCleanString(body.placeName, 200);
    const district = asCleanString(body.district, 120) || 'Pusat Kota';
    const address = asCleanString(body.address, 300) || placeName;
    const deviceUid = asCleanString(body.deviceUid, 128);
    const spaceCategory = asCleanString(body.spaceCategory, 40);
    const barrierType = asCleanString(body.barrierType, 200);
    const severity = asCleanString(body.severity, 32);
    const description = asCleanString(body.description, 1500);
    const latitude = Number(body.latitude);
    const longitude = Number(body.longitude);

    if (!placeName || !barrierType || !deviceUid) {
      return res.status(400).json({ error: 'placeName, barrierType, and deviceUid are required' });
    }
    if (!ALLOWED_CATEGORIES.has(spaceCategory)) {
      return res.status(400).json({ error: 'Invalid spaceCategory' });
    }
    if (!ALLOWED_SEVERITIES.has(severity)) {
      return res.status(400).json({ error: 'Invalid severity' });
    }
    if (!Number.isFinite(latitude) || latitude < -90 || latitude > 90) {
      return res.status(400).json({ error: 'Invalid latitude' });
    }
    if (!Number.isFinite(longitude) || longitude < -180 || longitude > 180) {
      return res.status(400).json({ error: 'Invalid longitude' });
    }

    const affectedGroups = Array.isArray(body.affectedGroups)
      ? body.affectedGroups
          .filter((g) => typeof g === 'string')
          .map((g) => g.trim().slice(0, 60))
          .filter(Boolean)
          .slice(0, 8)
      : [];

    const providedTicket = asCleanString(body.ticketCode, 40);
    const now = new Date();
    const datePart = now.toISOString().slice(0, 10).replaceAll('-', '');
    const ticketCode =
      providedTicket && /^(SMK|SR)-\d{8}-\d{4}$/.test(providedTicket)
        ? providedTicket
        : `SMK-${datePart}-${crypto.randomInt(1000, 9999)}`;

    const doc = {
      ticketCode,
      deviceUid,
      placeName,
      district,
      address,
      latitude,
      longitude,
      spaceCategory,
      barrierType,
      severity,
      affectedGroups,
      description,
      photoBeforeUrl: asCleanPhotoDataUrl(body.photoBeforeUrl),
      photoAfterUrl: null,
      status: 'pending',
      adminNote: '',
      assignedTeam: '',
      createdAt: now.toISOString(),
      updatedAt: now.toISOString(),
    };

    const col = await getReportsCollection();
    const result = await col.insertOne(doc);
    return res.status(201).json({ ...doc, _id: result.insertedId });
  } catch (err) {
    return res.status(500).json({ error: 'Failed to create report' });
  }
});

app.patch('/api/reports/:id', requireAdmin, async (req, res) => {
  try {
    const rawId = asCleanString(req.params.id, 64);
    if (!ObjectId.isValid(rawId)) {
      return res.status(400).json({ error: 'Invalid report id' });
    }

    const body = req.body || {};
    const status = asCleanString(body.status, 32);
    if (!ALLOWED_STATUSES.has(status)) {
      return res.status(400).json({ error: 'Invalid status' });
    }

    const updateFields = {
      status,
      adminNote: asCleanString(body.adminNote, 1000),
      assignedTeam: asCleanString(body.assignedTeam, 100),
      updatedAt: new Date().toISOString(),
    };

    const afterPhoto = asCleanPhotoDataUrl(body.photoAfterUrl);
    if (afterPhoto) {
      updateFields.photoAfterUrl = afterPhoto;
    }

    const col = await getReportsCollection();
    const updated = await col.findOneAndUpdate(
      { _id: new ObjectId(rawId) },
      { $set: updateFields },
      { returnDocument: 'after' }
    );

    if (!updated) {
      return res.status(404).json({ error: 'Report not found' });
    }
    return res.json(updated);
  } catch (err) {
    return res.status(500).json({ error: 'Failed to update report' });
  }
});

app.listen(PORT, '0.0.0.0', () => {
  console.log(`Suara Masyarakat Kecil API listening on port ${PORT}`);
});
