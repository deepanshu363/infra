import { ReactNode } from 'react';
import { WIDTH } from '../../../styles/sizes';

type CardProps = {
  children: ReactNode;
  title: string;
};

export const Card = ({ children, title }: CardProps) => (
  <div style={{ flexGrow: 1, flexBasis: '33%', minWidth: WIDTH.regular, marginBottom: 20 }}>
    <h2 style={{ fontSize: 20, margin: '5px 15px 10px' }}>{title}</h2>
    <div>{children}</div>
  </div>
);
