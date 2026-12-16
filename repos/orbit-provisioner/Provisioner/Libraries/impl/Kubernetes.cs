namespace Provisioner.Libraries.impl
{
    public class Kubernetes(ILogger<Kubernetes> logger) : IKubernetes
    {
        public string GetCertificate(int id, string productName)
        {
            logger.LogDebug("Getting the kubernetes certificate from file...");
            string filePath = "/home/orbit/kubernetes.crt";
            if (!File.Exists(filePath))
            {
                throw new FileNotFoundException(
                    "Failed to read the kubernetes certificate",
                    filePath
                );
            }
            string content = File.ReadAllText(filePath);
            var lines = content.Split('\n');
            for (int i = 1; i < lines.Length; i++)
            {
                if (lines[i].Length > 0)
                {
                    lines[i] = "        " + lines[i];
                }
            }
            return string.Join("\n", lines);
        }
    }
}
