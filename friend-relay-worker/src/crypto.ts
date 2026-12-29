const INVITE_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
const encoder = new TextEncoder();
const decoder = new TextDecoder();

function bytesToHex(bytes: Uint8Array): string {
  return Array.from(bytes, (b) => b.toString(16).padStart(2, "0")).join("");
}

function bytesToBase64Url(bytes: Uint8Array): string {
  let binary = "";
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

function base64UrlToBytes(input: string): Uint8Array {
  const normalized = input.replace(/-/g, "+").replace(/_/g, "/");
  const padding = normalized.length % 4 === 0 ? "" : "=".repeat(4 - (normalized.length % 4));
  const binary = atob(normalized + padding);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

export async function sha256Hex(value: string): Promise<string> {
  const digest = await crypto.subtle.digest("SHA-256", encoder.encode(value));
  return bytesToHex(new Uint8Array(digest));
}

export function randomToken(prefix: string, byteLength = 32): string {
  const bytes = new Uint8Array(byteLength);
  crypto.getRandomValues(bytes);
  return `${prefix}${bytesToBase64Url(bytes)}`;
}

/**
 * Generates an RFC 7636 PKCE code_verifier (43 base64url characters).
 */
export function randomPkceVerifier(): string {
  return randomToken("", 32);
}

/**
 * Computes the RFC 7636 S256 PKCE code_challenge for the given code_verifier.
 */
export async function pkceChallengeS256(verifier: string): Promise<string> {
  const digest = await crypto.subtle.digest("SHA-256", encoder.encode(verifier));
  return bytesToBase64Url(new Uint8Array(digest));
}

/**
 * Generates an invite code formatted as MAI-XXXX-XX using uniform rejection sampling.
 */
export function randomInviteCode(): string {
  const chars: string[] = [];
  const limit = Math.floor(256 / INVITE_ALPHABET.length) * INVITE_ALPHABET.length;
  const buf = new Uint8Array(16);
  while (chars.length < 6) {
    crypto.getRandomValues(buf);
    for (let i = 0; i < buf.length && chars.length < 6; i++) {
      if (buf[i] < limit) {
        chars.push(INVITE_ALPHABET[buf[i] % INVITE_ALPHABET.length]);
      }
    }
  }
  return `MAI-${chars.slice(0, 4).join("")}-${chars.slice(4, 6).join("")}`;
}

export function normalizeInviteCode(raw: string): string {
  return raw.trim().toUpperCase().replace(/\s+/g, "");
}

async function deriveAesKey(masterKey: string): Promise<CryptoKey> {
  if (!masterKey || masterKey.trim().length < 16) {
    throw new Error("TOKEN_ENC_KEY is missing or too short (minimum 16 characters)");
  }
  const keyMaterial = await crypto.subtle.digest("SHA-256", encoder.encode(masterKey));
  return crypto.subtle.importKey("raw", keyMaterial, { name: "AES-GCM" }, false, [
    "encrypt",
    "decrypt",
  ]);
}

export async function encryptSecret(plainText: string, masterKey: string): Promise<string> {
  if (!plainText) return "";
  const key = await deriveAesKey(masterKey);
  const iv = new Uint8Array(12);
  crypto.getRandomValues(iv);
  const encrypted = await crypto.subtle.encrypt(
    { name: "AES-GCM", iv },
    key,
    encoder.encode(plainText),
  );
  return `v1:${bytesToBase64Url(iv)}:${bytesToBase64Url(new Uint8Array(encrypted))}`;
}

export async function decryptSecret(cipherText: string, masterKey: string): Promise<string> {
  if (!cipherText) return "";
  const parts = cipherText.split(":");
  if (parts.length !== 3 || parts[0] !== "v1") {
    throw new Error("Unsupported encrypted token format");
  }
  const key = await deriveAesKey(masterKey);
  const iv = base64UrlToBytes(parts[1]);
  const encrypted = base64UrlToBytes(parts[2]);
  const decrypted = await crypto.subtle.decrypt(
    { name: "AES-GCM", iv: iv as BufferSource },
    key,
    encrypted as BufferSource,
  );
  return decoder.decode(decrypted);
}
