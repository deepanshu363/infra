import { CSSProperties, ReactNode } from 'react';

type BadgeProps = {
  children: ReactNode;
  type: 'default' | 'danger' | 'warning' | 'success';
  style?: CSSProperties;
};

export const Badge = ({ children, type, style = {} }: BadgeProps) => {
  const classes = {
    default: 'bg-secondary text-white',
    danger: 'bg-danger text-white',
    warning: 'bg-warning text-dark',
    success: 'bg-success text-white',
  };
  return (
    <span
      className={classes[type]}
      style={{
        ...style,
        display: 'inline-block',
        padding: '4px 6px',
        borderRadius: 15,
        margin: '-5px 0',
      }}
    >
      {children}
    </span>
  );
};
