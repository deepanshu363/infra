using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;

namespace RadarBackend.Repositories.impl
{
    public class ProvisioningRepository(BaseContext context, TimeProvider timeProvider) : IProvisioningRepository
    {
        /// <summary>
        /// Activates the selected server
        /// </summary>
        /// <param name="serverId">The server id</param>
        public void Activate(int serverId)
        {
            var server = context.Servers.Single(s => s.Id == serverId);
            server.Active = true;
            context.SaveChanges();
        }

        /// <summary>
        /// Get server by id.
        /// </summary>
        /// <param name="id">The server id</param>
        /// <returns>The server object</returns>
        public Server? GetServer(int id)
        {
            return context.Servers.SingleOrDefault(s => s.Id == id);
        }

        /// <summary>
        /// Get server status by server id.
        /// </summary>
        /// <param name="id">The server id.</param>
        /// <returns></returns>
        public string GetServerStatus(int id)
        {
            var server = context.Servers.AsNoTracking().Include(s => s.StatusNavigation).SingleOrDefault(p => p.Id == id);
            if (server != null)
            {
                return server.StatusNavigation.Status.Trim().ToLower();
            }
            return "none";
        }

        /// <summary>
        /// Update the status, id and ip for a server.
        /// </summary>
        /// <param name="serverId">The server id</param>
        /// <param name="ip">The ip adreess</param>
        /// <param name="vmName">The vm name</param>
        /// <param name="status">The operation status</param>
        public void UpdateServerStatus(int serverId, string ip, string vmName, string status)
        {
            var server = context.Servers.Single(s => s.Id == serverId);
            server.Ip = ip;
            server.VmName = vmName;
            server.Status = context.ServerStatuses.Single(s => s.Status == status).Id;
            context.SaveChanges();
        }

        /// <summary>
        /// Update the the log for server provisioning
        /// </summary>
        /// <param name="Data">The Id of the server,the log message, and operation </param>
        public void UpdateProvisioningLog(ServerLogging Data)
        {
            var server = context.Servers.Single(s => s.Id == Data.Id);
            context.ServerLoggings.Add(Data);
            context.SaveChanges();
        }

        /// <summary>
        /// Set server to inactive
        /// </summary>
        /// <param name="serverId">The id of the server to set to inactive</param>
        public void DeleteServer(int serverId)
        {
            context.Servers.Remove(context.Servers.Single(s => s.Id == serverId));
            context.SaveChanges();
        }

        /// <summary>
        /// Create a new server
        /// </summary>
        /// <param name="server">The server to be created</param>
        /// <returns>The server id</returns>
        public int CreateServer(Server server)
        {
            server.StatusNavigation = context.ServerStatuses.Single(s => s.Status == "None");
            context.Servers.Add(server);
            context.SaveChanges();
            var log = new ServerLogging
            {
                Id = server.Id,
                Operation = "create",
                Type = "Info",
                CreatedOn = timeProvider.GetUtcNow().UtcDateTime,
                Message = "Initialized server.",
            };
            context.ServerLoggings.Add(log);
            context.SaveChanges();
            return server.Id;
        }

        /// <summary>
        /// Get the names of active VMs
        /// </summary>
        /// <returns>List of VM names</returns>
        public IEnumerable<string> GetActiveVMs()
        {
            return context.Servers.AsNoTracking().Where(s => s.Active && s.VmName != null).Select(s => s.VmName!).ToList();
        }

        /// <summary>
        /// Gets the creation time of the server for the product that the build record belongs to.
        /// </summary>
        /// <param name="buildRecordId">The build record id</param>
        /// <returns>The server creation time</returns>
        public DateTime? GetServerCreationTime(int buildRecordId)
        {
            var build = context.BuildRecords.AsNoTracking().Single(b => b.BuildRecordId == buildRecordId);
            var server = context.Servers.AsNoTracking().SingleOrDefault(s => s.ProductId == build.ProductId && s.Active);
            if (server == null)
            {
                return null;
            }
            return server.CreatedOn;
        }
    }
}
