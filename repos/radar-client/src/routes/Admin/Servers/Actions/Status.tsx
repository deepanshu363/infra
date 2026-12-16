import { Server } from '../../../../redux/slices/servers/types';

type StatusProps = {
  server: Server;
};

export const Status = ({ server }: StatusProps) => (
  <a
    href="#"
    className={server.Status === 'Error' ? 'text-danger' : 'text-primary'}
    style={{ textDecoration: 'underline' }}
  >
    {server.Status}
  </a>
);
