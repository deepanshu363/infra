import { describe, expect, it, vi } from 'vitest';
import reducer, {
  initialState,
  FETCH_PRODUCTS,
  FETCH_PRODUCTS_FULFILLED,
  FETCH_PRODUCTS_REJECTED,
  SET_PRODUCT,
  SET_PRODUCT_SHORT_NAME,
  SET_PRODUCT_LONG_NAME,
  CREATE_PRODUCT,
  CREATE_PRODUCT_FULFILLED,
  CREATE_PRODUCT_REJECTED,
  UPDATE_PRODUCT,
  UPDATE_PRODUCT_PAUSED,
  UPDATE_PRODUCT_FULFILLED,
  UPDATE_PRODUCT_REJECTED,
  UPDATE_PRODUCT_WITH_CONFIRMATION,
  SET_COMPONENT,
  SET_COMPONENT_SHORT_NAME,
  SET_COMPONENT_LONG_NAME,
  SET_COMPONENT_WHITELISTING_MILESTONE,
  CREATE_COMPONENT,
  CREATE_COMPONENT_FULFILLED,
  CREATE_COMPONENT_REJECTED,
  UPDATE_COMPONENT,
  UPDATE_COMPONENT_FULFILLED,
  UPDATE_COMPONENT_REJECTED,
  SET_VERSION,
  SET_VERSION_ACTIVE,
  SET_VERSION_NEXT_BUILD_NUMBER,
  UPDATE_VERSION,
  UPDATE_VERSION_FULFILLED,
  UPDATE_VERSION_REJECTED,
  FETCH_MILESTONES,
  FETCH_MILESTONES_FULFILLED,
  FETCH_MILESTONES_REJECTED,
  SET_COMPONENT_ACTIVE,
  ADD_WHITELIST_EXCLUSION,
  DELETE_WHITELIST_EXCLUSION,
  UPDATE_WHITELIST_EXCLUSION,
} from '.';
import * as helpers from './helpers';
import { mocks } from './mocks';
import { UPDATE_CAN_KEEP_FULFILLED, UPDATE_VM_SIZE_FULFILLED } from '../products';

const getComponentsMock = vi.spyOn(helpers, 'getComponents');
const getVersionsMock = vi.spyOn(helpers, 'getVersions');
const sortProductsMock = vi.spyOn(helpers, 'sortProducts');
const sortMilestonesMock = vi.spyOn(helpers, 'sortMilestones');

describe('launchpad reducer', () => {
  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('FETCH_PRODUCTS', () => {
    expect(
      reducer(
        {
          ...initialState,
          error: 'ERROR',
        },
        FETCH_PRODUCTS(),
      ),
    ).toEqual({
      ...initialState,
      fetchingProducts: true,
    });
  });

  it('FETCH_PRODUCTS_FULFILLED when product is not found', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetchingProducts: true,
        },
        FETCH_PRODUCTS_FULFILLED([{ ...mocks.product, ComponentConfigs: [mocks.component] }]),
      ),
    ).toEqual({
      ...initialState,
      allProducts: [{ ...mocks.product, ComponentConfigs: [mocks.component] }],
      products: [{ ...mocks.product, ComponentConfigs: [mocks.component] }],
    });
    expect(sortProductsMock).toHaveBeenCalled();
    expect(getComponentsMock).toHaveBeenCalled();
    expect(getVersionsMock).toHaveBeenCalled();
  });

  it('FETCH_PRODUCTS_FULFILLED when product is found', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetchingProducts: true,
          product: {
            ...initialState.product,
            id: '1',
          },
          milestones: [mocks.milestone],
        },
        FETCH_PRODUCTS_FULFILLED([{ ...mocks.product, ComponentConfigs: [mocks.component] }]),
      ),
    ).toEqual({
      ...initialState,
      allProducts: [{ ...mocks.product, ComponentConfigs: [mocks.component] }],
      products: [{ ...mocks.product, ComponentConfigs: [mocks.component] }],
      product: mocks.productForm,
      components: [mocks.component],
      versions: [],
      milestones: [mocks.milestone],
    });
  });

  it('FETCH_PRODUCTS_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetchingProducts: true,
        },
        FETCH_PRODUCTS_REJECTED('oops'),
      ),
    ).toEqual({
      ...initialState,
      error: 'oops',
    });
  });

  it('FETCH_MILESTONES', () => {
    expect(
      reducer(
        {
          ...initialState,
          error: 'ERROR',
        },
        FETCH_MILESTONES(20),
      ),
    ).toEqual({
      ...initialState,
      fetchingMilestones: true,
    });
  });

  it('FETCH_MILESTONES_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetchingMilestones: true,
        },
        FETCH_MILESTONES_FULFILLED([mocks.milestone]),
      ),
    ).toEqual({
      ...initialState,
      milestones: [mocks.milestone],
    });
    expect(sortMilestonesMock).toHaveBeenCalled();
  });

  it('FETCH_MILESTONES_REJECTED', () => {
    expect(
      reducer(
        {
          ...initialState,
          fetchingMilestones: true,
        },
        FETCH_MILESTONES_REJECTED('oops'),
      ),
    ).toEqual({
      ...initialState,
      error: 'oops',
    });
  });

  it('SET_PRODUCT to an empty one', () => {
    expect(
      reducer(
        {
          ...initialState,
          versions: [mocks.version],
        },
        SET_PRODUCT(''),
      ),
    ).toEqual({
      ...initialState,
      product: mocks.emptyProductForm,
      components: [],
      component: {
        ...mocks.emptyComponentForm,
        productId: 0,
      },
      versions: [],
      version: mocks.emptyVersionForm,
    });
    expect(getComponentsMock).toHaveBeenCalled();
  });

  it('SET_PRODUCT to a valid one', () => {
    expect(
      reducer(
        {
          ...initialState,
          products: [mocks.product],
          versions: [mocks.version],
        },
        SET_PRODUCT('1'),
      ),
    ).toEqual({
      ...initialState,
      products: [mocks.product],
      product: mocks.productForm,
      components: [],
      component: mocks.emptyComponentForm,
      versions: [],
      version: mocks.emptyVersionForm,
    });
    expect(getComponentsMock).toHaveBeenCalled();
  });

  it('SET_PRODUCT_SHORT_NAME', () => {
    expect(reducer(initialState, SET_PRODUCT_SHORT_NAME('DUMMY'))).toEqual({
      ...initialState,
      product: { ...initialState.product, shortName: 'DUMMY' },
    });
  });

  it('SET_PRODUCT_LONG_NAME', () => {
    expect(reducer(initialState, SET_PRODUCT_LONG_NAME('DUMMY'))).toEqual({
      ...initialState,
      product: { ...initialState.product, longName: 'DUMMY' },
    });
  });

  it('CREATE_PRODUCT', () => {
    expect(reducer(initialState, CREATE_PRODUCT())).toEqual({
      ...initialState,
      managing: true,
    });
  });

  it('CREATE_PRODUCT_FULFILLED', () => {
    expect(reducer({ ...initialState, managing: true }, CREATE_PRODUCT_FULFILLED(123))).toEqual({
      ...initialState,
      product: {
        ...initialState.product,
        id: '123',
      },
      component: {
        ...initialState.component,
        productId: 123,
      },
    });
  });

  it('CREATE_PRODUCT_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, CREATE_PRODUCT_REJECTED('oops'))).toEqual(
      initialState,
    );
  });

  it('UPDATE_PRODUCT', () => {
    expect(
      reducer(
        {
          ...initialState,
          product: {
            ...initialState.product,
            user_warned: true,
          },
        },
        UPDATE_PRODUCT(),
      ),
    ).toEqual({
      ...initialState,
      managing: true,
    });
  });

  it('UPDATE_PRODUCT_WITH_CONFIRMATION', () => {
    expect(reducer(initialState, UPDATE_PRODUCT_WITH_CONFIRMATION())).toEqual({
      ...initialState,
      managing: true,
      product: {
        ...initialState.product,
        user_warned: true,
      },
    });
  });

  it('UPDATE_PRODUCT_PAUSED', () => {
    expect(reducer({ ...initialState, managing: true }, UPDATE_PRODUCT_PAUSED())).toEqual(
      initialState,
    );
  });

  it('UPDATE_PRODUCT_FULFILLED', () => {
    expect(reducer({ ...initialState, managing: true }, UPDATE_PRODUCT_FULFILLED())).toEqual(
      initialState,
    );
  });

  it('UPDATE_PRODUCT_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, UPDATE_PRODUCT_REJECTED('oops'))).toEqual(
      initialState,
    );
  });

  it('SET_COMPONENT to an empty one', () => {
    expect(
      reducer(
        {
          ...initialState,
          products: [mocks.product],
          product: mocks.productForm,
          components: [mocks.component],
          component: mocks.componentForm,
          versions: [mocks.version],
        },
        SET_COMPONENT(''),
      ),
    ).toEqual({
      ...initialState,
      products: [mocks.product],
      product: mocks.productForm,
      components: [mocks.component],
      component: {
        ...initialState.component,
        productId: 1,
      },
    });
    expect(getVersionsMock).toHaveBeenCalled();
  });

  it('SET_COMPONENT to a valid one', () => {
    expect(
      reducer(
        {
          ...initialState,
          products: [
            {
              ...mocks.product,
              Components: [mocks.version],
            },
          ],
          product: mocks.productForm,
          components: [mocks.component],
          component: mocks.componentForm,
          milestones: [mocks.milestone],
        },
        SET_COMPONENT('2'),
      ),
    ).toEqual({
      ...initialState,
      products: [
        {
          ...mocks.product,
          Components: [mocks.version],
        },
      ],
      product: mocks.productForm,
      components: [mocks.component],
      component: mocks.componentForm,
      versions: [mocks.version],
      milestones: [mocks.milestone],
    });
    expect(getVersionsMock).toHaveBeenCalled();
  });

  it('SET_COMPONENT_SHORT_NAME', () => {
    expect(reducer(initialState, SET_COMPONENT_SHORT_NAME('DUMMY'))).toEqual({
      ...initialState,
      component: { ...initialState.component, shortName: 'DUMMY' },
    });
  });

  it('SET_COMPONENT_LONG_NAME', () => {
    expect(reducer(initialState, SET_COMPONENT_LONG_NAME('DUMMY'))).toEqual({
      ...initialState,
      component: { ...initialState.component, longName: 'DUMMY' },
    });
  });

  it('SET_COMPONENT_WHITELISTING_MILESTONE', () => {
    expect(
      reducer(
        {
          ...initialState,
          milestones: [mocks.milestone],
        },
        SET_COMPONENT_WHITELISTING_MILESTONE('20'),
      ),
    ).toEqual({
      ...initialState,
      component: { ...initialState.component, whitelistingMilestone: 20 },
      milestones: [mocks.milestone],
    });
  });

  it('SET_COMPONENT_WHITELISTING_MILESTONE WITH NULL', () => {
    expect(
      reducer(
        {
          ...initialState,
          milestones: [mocks.milestone],
        },
        SET_COMPONENT_WHITELISTING_MILESTONE(''),
      ),
    ).toEqual({
      ...initialState,
      component: { ...initialState.component, whitelistingMilestone: 0 },
      milestones: [mocks.milestone],
    });
  });

  it('SET_COMPONENT_ACTIVE', () => {
    expect(reducer(initialState, SET_COMPONENT_ACTIVE(false))).toEqual({
      ...initialState,
      component: { ...initialState.component, active: false },
    });
  });

  it('CREATE_COMPONENT', () => {
    expect(reducer(initialState, CREATE_COMPONENT())).toEqual({
      ...initialState,
      managing: true,
    });
  });

  it('CREATE_COMPONENT_FULFILLED', () => {
    expect(reducer({ ...initialState, managing: true }, CREATE_COMPONENT_FULFILLED(123))).toEqual({
      ...initialState,
      component: {
        ...initialState.component,
        id: '123',
      },
    });
  });

  it('CREATE_COMPONENT_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, CREATE_COMPONENT_REJECTED('oops'))).toEqual(
      initialState,
    );
  });

  it('UPDATE_COMPONENT', () => {
    expect(reducer(initialState, UPDATE_COMPONENT())).toEqual({
      ...initialState,
      managing: true,
    });
  });

  it('UPDATE_COMPONENT_FULFILLED', () => {
    expect(reducer({ ...initialState, managing: true }, UPDATE_COMPONENT_FULFILLED())).toEqual(
      initialState,
    );
  });

  it('UPDATE_COMPONENT_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, UPDATE_COMPONENT_REJECTED('oops'))).toEqual(
      initialState,
    );
  });

  it('SET_VERSION to an empty one', () => {
    expect(
      reducer(
        {
          ...initialState,
          versions: [mocks.version],
          version: mocks.versionForm,
        },
        SET_VERSION(''),
      ),
    ).toEqual({
      ...initialState,
      versions: [mocks.version],
    });
  });

  it('SET_VERSION to a valid one', () => {
    expect(
      reducer(
        {
          ...initialState,
          versions: [mocks.version],
        },
        SET_VERSION('1'),
      ),
    ).toEqual({
      ...initialState,
      versions: [mocks.version],
      version: mocks.versionForm,
    });
  });

  it('SET_VERSION_ACTIVE', () => {
    expect(reducer(initialState, SET_VERSION_ACTIVE(false))).toEqual({
      ...initialState,
      version: { ...initialState.version, active: false },
    });
  });

  it('SET_VERSION_NEXT_BUILD_NUMBER', () => {
    expect(reducer(initialState, SET_VERSION_NEXT_BUILD_NUMBER(999))).toEqual({
      ...initialState,
      version: { ...initialState.version, nextBuildNumber: 999 },
    });
  });

  it('UPDATE_VERSION', () => {
    expect(reducer(initialState, UPDATE_VERSION())).toEqual({
      ...initialState,
      managing: true,
    });
  });

  it('UPDATE_VERSION_FULFILLED', () => {
    expect(reducer({ ...initialState, managing: true }, UPDATE_VERSION_FULFILLED())).toEqual(
      initialState,
    );
  });

  it('UPDATE_VERSION_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, UPDATE_VERSION_REJECTED('oops'))).toEqual(
      initialState,
    );
  });

  it('UPDATE_CAN_KEEP_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          allProducts: [mocks.product],
        },
        UPDATE_CAN_KEEP_FULFILLED({
          ProductID: 1,
          CanKeepNodeOnFailure: true,
        }),
      ),
    ).toEqual({
      ...initialState,
      allProducts: [
        {
          ...mocks.product,
          CanKeepNodeOnFailure: true,
        },
      ],
    });
  });

  it('UPDATE_VM_SIZE_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          allProducts: [mocks.product],
        },
        UPDATE_VM_SIZE_FULFILLED({
          ProductID: 1,
          MaxVMSize: 'medium',
        }),
      ),
    ).toEqual({
      ...initialState,
      allProducts: [
        {
          ...mocks.product,
          MaxVMSize: 'medium',
        },
      ],
    });
  });

  it('ADD_WHITELIST_EXLUSION', () => {
    expect(
      reducer(
        {
          ...initialState,
          component: mocks.componentForm,
        },
        ADD_WHITELIST_EXCLUSION(),
      ),
    ).toEqual({
      ...initialState,
      component: {
        ...mocks.componentForm,
        whitelistingExclusions: ['test.zip', ''],
      },
    });
  });

  it('DELETE_WHITELIST_EXLUSION', () => {
    expect(
      reducer(
        {
          ...initialState,
          component: mocks.componentForm,
        },

        DELETE_WHITELIST_EXCLUSION(0),
      ),
    ).toEqual({
      ...initialState,
      component: {
        ...mocks.componentForm,
        whitelistingExclusions: [],
      },
    });
  });

  it('UPDATE_WHITELIST_EXLUSION', () => {
    expect(
      reducer(
        {
          ...initialState,
          component: mocks.componentForm,
        },
        UPDATE_WHITELIST_EXCLUSION({ Key: 0, Value: 'updated.zip' }),
      ),
    ).toEqual({
      ...initialState,
      component: {
        ...mocks.componentForm,
        whitelistingExclusions: ['updated.zip'],
      },
    });
  });
});
