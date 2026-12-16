namespace RadarBackend.Queue
{
    public interface IMessageQueue
    {
        Task ProvisionServerAsync(
            string requestId,
            int id,
            string vmName,
            string productName,
            int productId,
            string vmSize,
            string token,
            string action,
            string templateName,
            string templateVersion,
            bool active
        );
        Task ReconfigureServerAsync(
            string requestId,
            int id,
            string vmName,
            string productName,
            int productId,
            string vmSize,
            string token,
            string action
        );
        Task RebootServerAsync(string requestId, int id, string vmName);
        Task DestroyServerAsync(string requestId, int id, string vmName);
    }
}
