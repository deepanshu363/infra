import { HIDE_MODAL } from '../../../redux/slices/modals';
import { ReactNode } from 'react';
import { RootState } from '../../../redux/store';
import { useDispatch } from 'react-redux';
import { WithDisabled } from '../Form/WithDisabled';

type BackdropProps = {
  children: ReactNode;
  disabled: (state: RootState) => boolean;
};

export const Backdrop = ({ children, disabled }: BackdropProps) => {
  const dispatch = useDispatch();
  return (
    <WithDisabled
      selector={disabled}
      style={{
        alignItems: 'flex-start',
        background: 'rgba(0,0,0,0.5)',
        cursor: 'pointer',
        display: 'flex',
        height: '100vh',
        justifyContent: 'center',
        left: 0,
        overflow: 'hidden',
        position: 'fixed',
        top: 0,
        width: '100vw',
        zIndex: 5000,
      }}
      onClick={() => dispatch(HIDE_MODAL())}
    >
      {children}
    </WithDisabled>
  );
};
