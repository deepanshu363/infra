import { permission } from './messages';
import { describe, expect, it } from 'vitest';

describe('messages', () => {
  describe('permissions', () => {
    it('should not make message for 0 permission', () => {
      expect(permission('items', [])).toBe('');
    });
    it('should make message for 1 permission', () => {
      expect(permission('items', ['create'])).toBe("You don't have permission to create items.");
    });
    it('should make message for 2 permissions', () => {
      expect(permission('items', ['create', 'edit'])).toBe(
        "You don't have permission to create or edit items.",
      );
    });
    it('should make message for 3 permissions', () => {
      expect(permission('items', ['create', 'edit', 'delete'])).toBe(
        "You don't have permission to create, edit or delete items.",
      );
    });
    it('should make message for 4 permissions', () => {
      expect(permission('items', ['view', 'create', 'edit', 'delete'])).toBe(
        "You don't have permission to view, create, edit or delete items.",
      );
    });
  });
});
