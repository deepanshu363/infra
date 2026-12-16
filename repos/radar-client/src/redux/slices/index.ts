import { combineReducers } from 'redux';
import build from './build';
import buildConfiguration from './configuration';
import buildNow from './buildNow';
import builds from './builds';
import common from './common';
import docker from './docker';
import jobs from './jobs';
import launchpad from './launchpad';
import logs from './logs';
import modals from './modals';
import navigation from './navigation';
import notifications from './notifications';
import permissions from './permissions';
import product from './product';
import products from './products';
import scripts from './scripts';
import servers from './servers';
import signing from './signing';
import tables from './tables';
import theme from './theme';
import toast from './toast';
import triggers from './triggers';
import user from './user';
import vault from './vault';
import webhook from './webhook';

export default combineReducers({
  build,
  buildConfiguration,
  buildNow,
  builds,
  common,
  docker,
  jobs,
  launchpad,
  logs,
  modals,
  navigation,
  notifications,
  permissions,
  product,
  products,
  scripts,
  servers,
  signing,
  tables,
  theme,
  toast,
  triggers,
  user,
  vault,
  webhook,
});
