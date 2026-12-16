import { Create } from './Actions/Create';
import { CREATE_JOB_API } from '../../../redux/epics/jobs/createJobEpic';
import { Delete } from './Actions/Delete';
import { DELETE_JOB_API } from '../../../redux/epics/jobs/deleteJobEpic';
import { FETCH_JOBS_BY_PRODUCT } from '../../../redux/slices/jobs';
import { IfAllowed } from '../../Auth/IfAllowed';
import { Job } from '../../../redux/slices/jobs/types';
import { Link } from './Actions/Link';
import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';
import { NoPermission } from '../../Auth/NoPermission';
import { SHOW_EDIT_JOB_MODAL } from '../../../redux/slices/modals';
import { UPDATE_JOB_API } from '../../../redux/epics/jobs/updateJobEpic';
import { useAppSelector } from '../../../hooks/useSelector';
import { usePermission } from '../../../hooks/usePermissions';
import { Webhook } from './Actions/Webhook';

export const JobsTable = () => {
  const productId = useAppSelector(state => state.product.id);
  const unless = !usePermission(DELETE_JOB_API, productId);
  const action = (job: Job) => SHOW_EDIT_JOB_MODAL(job);
  return (
    <>
      <NoPermission
        item="jobs for this product"
        apis={[CREATE_JOB_API, UPDATE_JOB_API, DELETE_JOB_API]}
        productId={productId}
        style={{ margin: 15, marginBottom: 0 }}
      />
      <MemoryTable<Job>
        actions={[
          <IfAllowed api={CREATE_JOB_API} productId={productId}>
            <Create />
          </IfAllowed>,
        ]}
        id="jobs"
        fetch={FETCH_JOBS_BY_PRODUCT(productId)}
        help={true}
        columns={builder =>
          builder
            .STRING({ field: 'ComponentConfigLongName', human: 'Component', action })
            .STRING({ field: 'Name', action })
            .STRING({
              human: 'GitHub',
              field: 'GithubInstance',
              map: row => row.GithubInstance.Name,
              render: row => row.GithubInstance.Name,
              action,
            })
            .STRING({
              human: 'Repository',
              field: 'RepoName',
              map: row => row.RepoOwner.toLowerCase() + '/' + row.RepoName.toLowerCase(),
              render: row => row.RepoOwner.toLowerCase() + '/' + row.RepoName.toLowerCase(),
              action,
            })
            .BOOLEAN({ field: 'Active', action })
            .VIRTUAL({
              render: job => <Link job={job} />,
            })
            .VIRTUAL({
              render: job => <Webhook job={job} />,
            })
            .VIRTUAL({
              render: job => <Delete job={job} />,
              unless,
            })
        }
        selectors={{
          data: state => state.jobs.jobs.data,
          error: state => state.jobs.jobs.error,
          fetching: state => state.jobs.jobs.fetching,
        }}
      />
    </>
  );
};
