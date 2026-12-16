import { ReactNode } from 'react';

type BodyProps = {
  width: number;
  children: ReactNode;
};

export const Body = ({ children, width }: BodyProps) => (
  <div
    className="bg-body"
    style={{
      boxShadow: '0 0 30px 0 rgb(0,0,0,0.25)',
      cursor: 'default',
      display: 'flex',
      flexDirection: 'column',
      margin: 20,
      maxHeight: '85vh',
      top: '5vh',
      width,
    }}
    onClick={e => e.stopPropagation()}
  >
    {children}
  </div>
);
