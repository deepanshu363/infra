import { ActionsProps, DualListBox } from '../../Common/DualListBox';
import {
  ADD_PERMISSIONS_TO_PRODUCT_GROUP,
  ADD_PERMISSIONS_TO_USER_GROUP,
  ADD_USERS_TO_GROUP,
  FETCH_PRODUCT_GROUP,
  FETCH_USER_GROUP,
  REMOVE_PERMISSIONS_FROM_PRODUCT_GROUP,
  REMOVE_PERMISSIONS_FROM_USER_GROUP,
  REMOVE_USERS_FROM_GROUP,
  SET_AVAILABLE_FILTER,
  SET_ACTIVE_FILTER,
  SET_AVAILABLE_SELECTED_OPTIONS,
  SET_ACTIVE_SELECTED_OPTIONS,
} from '../../../redux/slices/permissions';
import { createAction } from '@reduxjs/toolkit';
import { FaSpinner } from 'react-icons/fa';
import { RootState } from '../../../redux/store';
import { ShowIf } from '../../Utility/Show';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useEffect } from 'react';
import { WithLoading } from '../../Utility/WithLoading';

export type EditPermissionGroupItemsProps = {
  id: number;
  item: 'users' | 'permissions';
};

const actions: {
  User: {
    users: ActionsProps;
    permissions: ActionsProps;
  };
  Product: {
    users: ActionsProps;
    permissions: ActionsProps;
  };
} = {
  User: {
    users: {
      add: ADD_USERS_TO_GROUP,
      remove: REMOVE_USERS_FROM_GROUP,
    },
    permissions: {
      add: ADD_PERMISSIONS_TO_USER_GROUP,
      remove: REMOVE_PERMISSIONS_FROM_USER_GROUP,
    },
  },
  Product: {
    users: {
      add: createAction('EMPTY'),
      remove: createAction('EMPTY'),
    },
    permissions: {
      add: ADD_PERMISSIONS_TO_PRODUCT_GROUP,
      remove: REMOVE_PERMISSIONS_FROM_PRODUCT_GROUP,
    },
  },
};

export const EditPermissionGroupItems = ({ id, item }: EditPermissionGroupItemsProps) => {
  const dispatch = useDispatch();
  const type = useAppSelector(state => state.permissions.type);
  useEffect(() => {
    if (type === 'User') {
      dispatch(FETCH_USER_GROUP(id));
    } else {
      dispatch(FETCH_PRODUCT_GROUP(id));
    }
    return () => {
      dispatch(SET_AVAILABLE_FILTER(''));
      dispatch(SET_ACTIVE_FILTER(''));
      dispatch(SET_AVAILABLE_SELECTED_OPTIONS([]));
      dispatch(SET_ACTIVE_SELECTED_OPTIONS([]));
    };
  }, [dispatch, id, type]);
  const managing = useAppSelector(state => state.permissions.managing);
  return (
    <WithLoading
      what="group"
      selector={state => state.permissions.fetchingGroup}
      error={state => state.permissions.fetchingGroupError}
      style={{ margin: 0 }}
    >
      <div>
        <ShowIf value={managing}>
          <div
            style={{
              position: 'absolute',
              zIndex: 1,
              top: 0,
              left: '50%',
              marginLeft: -12,
              fontSize: 24,
            }}
          >
            <FaSpinner className="icon-spin" />
          </div>
        </ShowIf>
        <DualListBox
          actions={actions[type][item]}
          disabled={managing}
          options={{
            available: (state: RootState) =>
              state.permissions[item]
                .map(u => (typeof u === 'string' ? u : u.name))
                .filter(
                  o =>
                    state.permissions.active[item]
                      .map(u => (typeof u === 'string' ? u : u.name))
                      .indexOf(o) === -1,
                ),
            active: (state: RootState) =>
              state.permissions.active[item].map(u => (typeof u === 'string' ? u : u.name)),
          }}
          filters={{
            available: {
              action: SET_AVAILABLE_FILTER,
              selector: state => state.permissions.filters.available,
            },
            active: {
              action: SET_ACTIVE_FILTER,
              selector: state => state.permissions.filters.active,
            },
          }}
          selected={{
            available: {
              action: SET_AVAILABLE_SELECTED_OPTIONS,
              selector: state => state.permissions.selected.available,
            },
            active: {
              action: SET_ACTIVE_SELECTED_OPTIONS,
              selector: state => state.permissions.selected.active,
            },
          }}
        />
      </div>
    </WithLoading>
  );
};
