import { DumbTable } from '../Common/DumbTable/DumbTable';
import { ExternalLink } from '../Utility/ExternalLink';
import { LocalTime } from '../Utility/LocalTime';
import { Modal } from '../Common/Modal/Modal';
import { QwietAiScan } from '../../redux/slices/build/types';
import { useAppSelector } from '../../hooks/useSelector';

/**
 * Modal to display qwiet ai scans
 */
export const QwietAiScansModal = () => {
  const props = useAppSelector(state => state.modals.qwietAi);
  if (!props) {
    return null;
  }
  return (
    <Modal title="Qwiet ai scans" margin={0}>
      <DumbTable<QwietAiScan<null>>
        item="scans"
        marginBottom={0}
        data={state => state.modals.qwietAi ?? []}
        fetching={() => false}
        error={() => ''}
        columns={[
          {
            name: 'App name',
            selector: row => row.AppName,
          },
          { name: 'Branch', selector: row => row.Branch ?? <em>N/A</em> },
          { name: 'Timestamp', selector: row => <LocalTime utc={row.Timestamp} /> },
          {
            name: 'Link',
            selector: row => (
              <ExternalLink icon href={row.Url}>
                Open scan page
              </ExternalLink>
            ),
          },
        ]}
      />
    </Modal>
  );
};
