import { CSSProperties, MouseEventHandler, ReactNode } from 'react';
import { Alert } from 'react-bootstrap';
import { MdCheckCircle, MdClose, MdError, MdInfo, MdWarning } from 'react-icons/md';

type MessageProps = {
  close?: boolean;
  icon?: ReactNode;
  variant: 'danger' | 'info' | 'success' | 'warning';
  children: ReactNode;
  style?: CSSProperties;
  onClick?: MouseEventHandler;
  onMouseEnter?: MouseEventHandler;
  onMouseLeave?: MouseEventHandler;
};

export const Message = ({
  close = false,
  icon,
  variant,
  children,
  style,
  onClick,
  onMouseEnter,
  onMouseLeave,
}: MessageProps) => {
  const _icon =
    icon ??
    {
      danger: <MdError />,
      info: <MdInfo />,
      success: <MdCheckCircle />,
      warning: <MdWarning />,
    }[variant];
  const _close = close ? (
    <div style={{ marginLeft: 10 }}>
      <MdClose />
    </div>
  ) : (
    <></>
  );
  return (
    <Alert
      variant={variant}
      style={{ display: 'flex', ...style }}
      onClick={onClick}
      onMouseEnter={onMouseEnter}
      onMouseLeave={onMouseLeave}
    >
      <div style={{ marginRight: 10 }}>{_icon}</div>
      <div style={{ flexGrow: 1 }}>{children}</div>
      {_close}
    </Alert>
  );
};
