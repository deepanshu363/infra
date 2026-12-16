namespace Provisioner.Libraries
{
    public interface IKubernetes
    {
        string GetCertificate(int id, string productName);
    }
}
