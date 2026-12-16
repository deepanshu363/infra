import { CSSProperties, MouseEventHandler } from 'react';
import { HOVER_OFF, HOVER_ON } from '../../../../redux/slices/common';
import { HoveredState } from '../../../../redux/slices/common/types';
import { IconWithText, IconWithTextProps } from './IconWithText';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

export const headerButtonStyle: CSSProperties = {
  alignItems: 'center',
  alignSelf: 'center',
  border: 'none',
  borderRadius: 32,
  display: 'flex',
  height: 32,
  marginLeft: 5,
  outline: 'none',
  overflow: 'hidden',
  padding: 0,
  textAlign: 'center',
  textDecoration: 'none',
  transition: 'all 350ms',
  width: 32,
};

type HeaderButtonProps = IconWithTextProps & {
  disabled?: boolean;
  name: keyof HoveredState;
  onClick: MouseEventHandler;
};

/**
 * Used to display buttons in the top right corner of the application.
 */
export const HeaderButton = ({
  disabled = false,
  name,
  title,
  children,
  onClick,
}: HeaderButtonProps) => {
  const dispatch = useDispatch();
  const hovered = useAppSelector(state => state.common.hovered[name]);
  let classes = '';
  if (disabled) {
    classes = 'bg-secondary bg-opacity-25 text-secondary';
  } else if (hovered) {
    classes = 'bg-secondary text-white';
  } else {
    classes = 'bg-secondary bg-opacity-50 text-white';
  }
  return (
    <div
      style={{ display: 'flex', alignSelf: 'center' }}
      onMouseEnter={() => dispatch(HOVER_ON(name))}
      onMouseLeave={() => dispatch(HOVER_OFF(name))}
    >
      <button
        className={classes}
        disabled={disabled}
        onClick={onClick}
        style={{ ...headerButtonStyle, width: hovered ? undefined : 32 }}
      >
        <IconWithText title={title}>{children}</IconWithText>
      </button>
    </div>
  );
};
