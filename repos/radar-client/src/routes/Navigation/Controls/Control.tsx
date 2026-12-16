import { AnyAction } from 'redux';
import { ReactNode } from 'react';
import { Hovered } from '../../Utility/Hovered';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

type ControlProps = {
  action: AnyAction;
  icon: ReactNode;
  name: string;
  className?: string;
};

export const Control = ({ action, icon, name, className }: ControlProps) => {
  const dispatch = useDispatch();
  const width = useAppSelector(state => Math.max(25, state.navigation.width / 4));
  if (width < 80) {
    // hide the name when the navigation is less than 300 pixels in width
    name = '';
  }
  return (
    <div
      className={className + ' border border-gray'}
      style={{
        borderLeft: 0,
        display: 'inline-block',
        padding: 3,
        textAlign: 'center',
        width,
      }}
    >
      <Hovered on="text-primary" onClick={() => dispatch(action)}>
        {icon} {name}
      </Hovered>
    </div>
  );
};
