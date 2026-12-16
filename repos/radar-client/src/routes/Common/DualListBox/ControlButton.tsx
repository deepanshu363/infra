import { Button } from 'react-bootstrap';
import { PayloadActionCreator } from '@reduxjs/toolkit';
import { ReactNode } from 'react';
import { RootState } from '../../../redux/store';
import { useAppSelector } from '../../../hooks/useSelector';
import { shallowEqual, useDispatch } from 'react-redux';

type ControlButtonProps = {
  children: ReactNode;
  action: PayloadActionCreator<string[]>;
  selector: (state: RootState) => string[];
};

export const ControlButton = ({ action, children, selector }: ControlButtonProps) => {
  const selected = useAppSelector(selector, shallowEqual);
  const dispatch = useDispatch();
  return (
    <Button
      onClick={() => dispatch(action(selected))}
      style={{ marginBottom: 5, border: '1px solid rgba(0,0,0,0.1)' }}
      variant="light"
    >
      {children}
    </Button>
  );
};
