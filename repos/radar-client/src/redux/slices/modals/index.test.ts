import { describe, expect, it } from 'vitest';
import reducer, {
  initialState,
  HIDE_MODAL,
  SHOW_BUILD_NOW_MODAL,
  SHOW_CONFIRMATION_MODAL,
  SHOW_CONFIRMATION_WITH_ACTION_MODAL,
  SHOW_CONSOLE_MODAL,
  SHOW_EDIT_BUILD_CONFIGURATION_GROUP_MODAL,
  SHOW_EDIT_BUILD_CONFIGURATION_VALUE_GROUPS_MODAL,
  SHOW_EDIT_BUILD_CONFIGURATION_VALUE_MODAL,
  SHOW_EDIT_CREDENTIAL_MODAL,
  SHOW_EDIT_DOCKER_IMAGE_MODAL,
  SHOW_EDIT_PERMISSION_GROUP_ITEMS_MODAL,
  SHOW_EDIT_PERMISSION_GROUP_MODAL,
  SHOW_EDIT_TRIGGER_MODAL,
  SHOW_MILESTONE_ACTIONS_MODAL,
  SHOW_POPUP_MODAL,
  SHOW_PRODUCT_SERVER_LIMIT_CHART_MODAL,
  SHOW_PRODUCT_SERVER_LOGS_MODAL,
  SHOW_PROVISION_SERVERS_MODAL,
  SHOW_SERVER_SCRIPTS_MODAL,
  SHOW_TEST_SUITE_DETAILS_MODAL,
  SHOW_WEBHOOK_URL_MODAL,
  SHOW_EDIT_JOB_MODAL,
} from '.';

import {
  CREATE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  CREATE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  DELETE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  DELETE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_FULFILLED,
  UPDATE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  UPDATE_BUILD_CONFIGURATION_VALUE_FULFILLED,
} from '../configuration';
import { DELETE_JOB_FULFILLED } from '../jobs';
import {
  DESTROY_SERVERS_FULFILLED,
  DESTROY_SERVER_FULFILLED,
  PROVISION_SERVERS_FULFILLED,
  PROVISION_SERVER_FULFILLED,
  REBOOT_SERVERS_FULFILLED,
  REBOOT_SERVER_FULFILLED,
  RECONFIGURE_SERVERS_FULFILLED,
  RECONFIGURE_SERVER_FULFILLED,
} from '../servers';
import {
  CREATE_PRODUCT_GROUP_FULFILLED,
  CREATE_USER_GROUP_FULFILLED,
  DELETE_PRODUCT_GROUP_FULFILLED,
  DELETE_USER_GROUP_FULFILLED,
  EDIT_PRODUCT_GROUP_FULFILLED,
  EDIT_USER_GROUP_FULFILLED,
} from '../permissions';
import {
  CREATE_DOCKER_IMAGE_FULFILLED,
  DELETE_DOCKER_IMAGE_FULFILLED,
  UPDATE_DOCKER_IMAGE_FULFILLED,
} from '../docker';
import {
  CREATE_TRIGGER_FULFILLED,
  DELETE_TRIGGER_FULFILLED,
  UPDATE_TRIGGER_FULFILLED,
} from '../triggers';
import {
  CREATE_CREDENTIAL_FULFILLED,
  DELETE_CREDENTIAL_FULFILLED,
  UPDATE_CREDENTIAL_FULFILLED,
} from '../vault';
import { mock_jobs } from '../../../test/mocks/jobs';

describe('modals reducers', () => {
  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('SHOW_BUILD_NOW_MODAL', () => {
    expect(reducer(initialState, SHOW_BUILD_NOW_MODAL(1 as any))).toEqual({
      ...initialState,
      buildNow: 1,
    });
  });

  it('SHOW_CONFIRMATION_MODAL', () => {
    expect(reducer(initialState, SHOW_CONFIRMATION_MODAL(1 as any))).toEqual({
      ...initialState,
      confirmation: 1,
    });
  });

  it('SHOW_CONFIRMATION_WITH_ACTION_MODAL', () => {
    expect(reducer(initialState, SHOW_CONFIRMATION_WITH_ACTION_MODAL(1 as any))).toEqual({
      ...initialState,
      confirmationWithAction: 1,
    });
  });

  it('SHOW_CONSOLE_MODAL', () => {
    expect(reducer(initialState, SHOW_CONSOLE_MODAL())).toEqual({
      ...initialState,
      console: true,
    });
  });

  it('SHOW_EDIT_BUILD_CONFIGURATION_GROUP_MODAL for create', () => {
    expect(reducer(initialState, SHOW_EDIT_BUILD_CONFIGURATION_GROUP_MODAL())).toEqual({
      ...initialState,
      editBuildConfigurationGroup: { operation: 'create' },
    });
  });

  it('SHOW_EDIT_BUILD_CONFIGURATION_GROUP_MODAL for edit', () => {
    expect(reducer(initialState, SHOW_EDIT_BUILD_CONFIGURATION_GROUP_MODAL(1 as any))).toEqual({
      ...initialState,
      editBuildConfigurationGroup: { operation: 'edit' },
    });
  });

  it('SHOW_EDIT_BUILD_CONFIGURATION_VALUE_GROUPS_MODAL', () => {
    expect(
      reducer(initialState, SHOW_EDIT_BUILD_CONFIGURATION_VALUE_GROUPS_MODAL(1 as any)),
    ).toEqual({
      ...initialState,
      editBuildConfigurationValueGroups: 1,
    });
  });

  it('SHOW_EDIT_BUILD_CONFIGURATION_VALUE_MODAL for create', () => {
    expect(reducer(initialState, SHOW_EDIT_BUILD_CONFIGURATION_VALUE_MODAL())).toEqual({
      ...initialState,
      editBuildConfigurationValue: { operation: 'create' },
    });
  });

  it('SHOW_EDIT_BUILD_CONFIGURATION_VALUE_MODAL for edit', () => {
    expect(reducer(initialState, SHOW_EDIT_BUILD_CONFIGURATION_VALUE_MODAL(1 as any))).toEqual({
      ...initialState,
      editBuildConfigurationValue: { operation: 'edit' },
    });
  });

  it('SHOW_EDIT_CREDENTIAL_MODAL for create', () => {
    expect(reducer(initialState, SHOW_EDIT_CREDENTIAL_MODAL())).toEqual({
      ...initialState,
      editCredential: { operation: 'create' },
    });
  });

  it('SHOW_EDIT_CREDENTIAL_MODAL for edit', () => {
    expect(
      reducer(
        initialState,
        SHOW_EDIT_CREDENTIAL_MODAL({
          Access: null,
          Available: true,
          Custom: true,
          Description: 'test description',
          Id: 'test id',
          Optional: true,
          Secret: null,
          Type: 'usernamePassword',
          Username: 'test user',
        }),
      ),
    ).toEqual({
      ...initialState,
      editCredential: { operation: 'edit' },
    });
  });

  it('SHOW_EDIT_JOB_MODAL for create', () => {
    expect(reducer(initialState, SHOW_EDIT_JOB_MODAL())).toEqual({
      ...initialState,
      editJob: { operation: 'create' },
    });
  });

  it('SHOW_EDIT_JOB_MODAL for edit', () => {
    expect(reducer(initialState, SHOW_EDIT_JOB_MODAL(mock_jobs[0]))).toEqual({
      ...initialState,
      editJob: { operation: 'edit' },
    });
  });

  it('SHOW_EDIT_PERMISSION_GROUP_ITEMS_MODAL', () => {
    expect(reducer(initialState, SHOW_EDIT_PERMISSION_GROUP_ITEMS_MODAL(1 as any))).toEqual({
      ...initialState,
      editPermissionGroupItems: 1,
    });
  });

  it('SHOW_EDIT_PERMISSION_GROUP_MODAL for create', () => {
    expect(reducer(initialState, SHOW_EDIT_PERMISSION_GROUP_MODAL())).toEqual({
      ...initialState,
      editPermissionGroup: { operation: 'create' },
    });
  });

  it('SHOW_EDIT_PERMISSION_GROUP_MODAL for edit', () => {
    expect(reducer(initialState, SHOW_EDIT_PERMISSION_GROUP_MODAL(1 as any))).toEqual({
      ...initialState,
      editPermissionGroup: { operation: 'edit' },
    });
  });

  it('SHOW_EDIT_PERMISSION_GROUP_MODAL when creating', () => {
    expect(reducer(initialState, SHOW_EDIT_TRIGGER_MODAL())).toEqual({
      ...initialState,
      editTrigger: { operation: 'create' },
    });
  });

  it('SHOW_EDIT_PERMISSION_GROUP_MODAL when editing', () => {
    expect(reducer(initialState, SHOW_EDIT_TRIGGER_MODAL(1 as any))).toEqual({
      ...initialState,
      editTrigger: { operation: 'edit' },
    });
  });

  it('SHOW_MILESTONE_ACTIONS_MODAL', () => {
    expect(reducer(initialState, SHOW_MILESTONE_ACTIONS_MODAL(1 as any))).toEqual({
      ...initialState,
      milestoneActions: 1,
    });
  });

  it('SHOW_POPUP_MODAL', () => {
    expect(reducer(initialState, SHOW_POPUP_MODAL(1 as any))).toEqual({
      ...initialState,
      popup: 1,
    });
  });

  it('SHOW_PRODUCT_SERVER_LIMIT_CHART_MODAL', () => {
    expect(reducer(initialState, SHOW_PRODUCT_SERVER_LIMIT_CHART_MODAL())).toEqual({
      ...initialState,
      productServerLimitChart: true,
    });
  });

  it('SHOW_PRODUCT_SERVER_LOGS_MODAL', () => {
    expect(reducer(initialState, SHOW_PRODUCT_SERVER_LOGS_MODAL(1 as any))).toEqual({
      ...initialState,
      productServerLogs: 1,
    });
  });

  it('SHOW_PROVISION_SERVERS_MODAL', () => {
    expect(reducer(initialState, SHOW_PROVISION_SERVERS_MODAL())).toEqual({
      ...initialState,
      provisionServers: true,
    });
  });

  it('SHOW_SERVER_SCRIPTS_MODAL', () => {
    expect(reducer(initialState, SHOW_SERVER_SCRIPTS_MODAL())).toEqual({
      ...initialState,
      serverScripts: true,
    });
  });

  it('SHOW_TEST_SUITE_DETAILS_MODAL', () => {
    expect(reducer(initialState, SHOW_TEST_SUITE_DETAILS_MODAL(1 as any))).toEqual({
      ...initialState,
      testSuite: 1,
    });
  });

  it('SHOW_WEBHOOK_URL_MODAL', () => {
    expect(reducer(initialState, SHOW_WEBHOOK_URL_MODAL(123))).toEqual({
      ...initialState,
      webhookUrl: true,
    });
  });

  it('SHOW_EDIT_DOCKER_IMAGE_MODAL for create', () => {
    expect(
      reducer(initialState, SHOW_EDIT_DOCKER_IMAGE_MODAL({ product: 'DUMMY', productId: 123 })),
    ).toEqual({
      ...initialState,
      editDockerImage: { operation: 'create' },
    });
  });

  it('SHOW_EDIT_DOCKER_IMAGE_MODAL for edit', () => {
    expect(
      reducer(
        initialState,
        SHOW_EDIT_DOCKER_IMAGE_MODAL({ product: 'DUMMY', productId: 123, image: 1 as any }),
      ),
    ).toEqual({
      ...initialState,
      editDockerImage: { operation: 'edit' },
    });
  });

  it('HIDE_MODAL', () => {
    expect(reducer({ popup: 1 as any }, HIDE_MODAL())).toEqual(initialState);
  });

  it('REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_FULFILLED closes modal', () => {
    expect(
      reducer(
        { popup: 1 as any },
        REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_FULFILLED({ CloseModal: true } as any),
      ),
    ).toEqual(initialState);
  });
  it('REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_FULFILLED does not close', () => {
    expect(
      reducer(
        { popup: 1 as any },
        REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_FULFILLED({ CloseModal: false } as any),
      ),
    ).toEqual({ popup: 1 });
  });

  it('extra HIDE_MODAL', () => {
    [
      CREATE_BUILD_CONFIGURATION_GROUP_FULFILLED,
      CREATE_BUILD_CONFIGURATION_VALUE_FULFILLED,
      DELETE_BUILD_CONFIGURATION_GROUP_FULFILLED,
      DELETE_BUILD_CONFIGURATION_VALUE_FULFILLED,
      UPDATE_BUILD_CONFIGURATION_GROUP_FULFILLED,
      UPDATE_BUILD_CONFIGURATION_VALUE_FULFILLED,
      DELETE_JOB_FULFILLED,
      DESTROY_SERVERS_FULFILLED,
      DESTROY_SERVER_FULFILLED,
      PROVISION_SERVERS_FULFILLED,
      PROVISION_SERVER_FULFILLED,
      REBOOT_SERVERS_FULFILLED,
      REBOOT_SERVER_FULFILLED,
      RECONFIGURE_SERVERS_FULFILLED,
      RECONFIGURE_SERVER_FULFILLED,
      CREATE_USER_GROUP_FULFILLED,
      CREATE_PRODUCT_GROUP_FULFILLED,
      DELETE_USER_GROUP_FULFILLED,
      DELETE_PRODUCT_GROUP_FULFILLED,
      EDIT_USER_GROUP_FULFILLED,
      EDIT_PRODUCT_GROUP_FULFILLED,
      CREATE_DOCKER_IMAGE_FULFILLED,
      DELETE_DOCKER_IMAGE_FULFILLED,
      UPDATE_DOCKER_IMAGE_FULFILLED,
      CREATE_TRIGGER_FULFILLED,
      DELETE_TRIGGER_FULFILLED,
      UPDATE_TRIGGER_FULFILLED,
      CREATE_CREDENTIAL_FULFILLED,
      UPDATE_CREDENTIAL_FULFILLED,
      DELETE_CREDENTIAL_FULFILLED,
    ].forEach((action: any) =>
      expect(reducer({ popup: 1 as any }, action())).toEqual(initialState),
    );
  });
});
