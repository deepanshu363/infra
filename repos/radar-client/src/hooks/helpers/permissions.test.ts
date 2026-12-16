import { apiToEndpoint, isAllowed } from './permissions';
import { UserPermissions } from '../../redux/slices/user/types';
import { describe, it, expect } from 'vitest';

const permissions: UserPermissions = {
  isRoot: false,
  global: ['GlobalController/GlobalMethod1', 'GlobalController/GlobalMethod2'],
  productGroups: [
    {
      name: 'PRODUCT_WRITE',
      permissions: ['ProductController/productMethod1', 'ProductController/ProductMethod2'],
      productIds: [1, 2, 3],
    },
    {
      name: 'PRODUCT_ADMIN',
      permissions: ['ProductController/Productmethod1', 'ProductController/ProductMethod3'],
      productIds: [3, 4, 5],
    },
  ],
};

describe('permissions', () => {
  describe('apiToEndpoint', () => {
    it('should return endpoint', () => {
      expect(
        apiToEndpoint({
          action: 'create',
          controller: 'Dummy',
          method: 'CreateDummy',
        }),
      ).toBe('DummyController/CreateDummy');
    });
  });
  describe('isAllowed', () => {
    it('should be false if no endpoint', () => {
      expect(isAllowed(permissions, '', 123)).toBe(false);
    });
    it('should be false if endpoint not found', () => {
      expect(isAllowed(permissions, 'DUMMY')).toBe(false);
      expect(isAllowed(permissions, 'DUMMY', 123)).toBe(false);
    });
    it('should be true if isRoot is true', () => {
      expect(isAllowed({ isRoot: true, global: [], productGroups: [] }, 'ANYTHING')).toBe(true);
      expect(isAllowed({ isRoot: true, global: [], productGroups: [] }, 'ANYTHING', 123)).toBe(
        true,
      );
    });
    it('should be true if has global permission', () => {
      expect(isAllowed(permissions, 'GlobalController/globalMethod1')).toBe(true);
      expect(isAllowed(permissions, 'GlobalController/Globalmethod2')).toBe(true);
    });
    [
      { endpoint: 'ProductController/Productmethod1', productId: 1 },
      { endpoint: 'ProductController/productMethod1', productId: 2 },
      { endpoint: 'ProductController/ProductMethod1', productId: 3 },
      { endpoint: 'ProductController/ProductMethod1', productId: 4 },
      { endpoint: 'productcontroller/productMethod1', productId: 5 },
      { endpoint: 'ProductController/Productmethod2', productId: 1 },
      { endpoint: 'ProductController/ProductMethod2', productId: 2 },
      { endpoint: 'productController/ProductMethod2', productId: 3 },
      { endpoint: 'Productcontroller/ProductMethod3', productId: 3 },
      { endpoint: 'ProductController/ProductMethod3', productId: 4 },
      { endpoint: 'ProductController/ProductMethod3', productId: 5 },
    ].forEach(test =>
      it(`should be true if has product no permission. endpoint: ${test.endpoint} product:${test.productId}`, () => {
        expect(isAllowed(permissions, test.endpoint, test.productId)).toBe(true);
      }),
    );
    [
      { endpoint: 'Productcontroller/Productmethod1', productId: 100 },
      { endpoint: 'productController/productMethod2', productId: 4 },
      { endpoint: 'productcontroller/productcethod2', productId: 5 },
      { endpoint: 'ProductController/ProductMethod3', productId: 1 },
      { endpoint: 'ProductController/ProductMethod3', productId: 2 },
    ].forEach(test =>
      it(`should be false if has product no permission. endpoint: ${test.endpoint} product:${test.productId}`, () => {
        expect(isAllowed(permissions, test.endpoint, test.productId)).toBe(false);
      }),
    );
  });
});
