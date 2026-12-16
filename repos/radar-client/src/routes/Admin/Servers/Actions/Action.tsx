import { Api } from '../../../../redux/helpers/types';
import { Button } from 'react-bootstrap';
import { IfAllowed } from '../../../Auth/IfAllowed';
import { Message } from './Message';
import { PayloadActionCreator } from '@reduxjs/toolkit';
import { ReactNode } from 'react';
import { SHOW_CONFIRMATION_WITH_ACTION_MODAL } from '../../../../redux/slices/modals';
import { useDispatch } from 'react-redux';

type ActionProps = {
  api: Api;
  title: string;
  action: PayloadActionCreator<void>;
  icon: ReactNode;
  type?: string;
};

export const Action = ({ api, title, action, icon, type = 'primary' }: ActionProps) => {
  const dispatch = useDispatch();
  return (
    <IfAllowed api={api}>
      <Button
        variant={type}
        style={{ marginRight: 7 }}
        onClick={() =>
          dispatch(
            SHOW_CONFIRMATION_WITH_ACTION_MODAL({
              action: () => dispatch(action()),
              loading: state => state.servers.managing,
              message: <Message action={title} />,
              title: `${title} servers`,
            }),
          )
        }
      >
        {icon} <span className="hidden-sm">{title}</span>
      </Button>
    </IfAllowed>
  );
};
