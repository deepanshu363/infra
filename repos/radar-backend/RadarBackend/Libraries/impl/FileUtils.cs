using System.Reflection;

namespace RadarBackend.Libraries.impl
{
    public class FileUtils(IWebHostEnvironment environment) : IFileUtils
    {
        public string ReadFile(string filePath)
        {
            string text;
            var path = Path.Combine(environment.ContentRootPath, filePath);
            using (var file = new StreamReader(path))
            {
                text = file.ReadToEnd();
            }
            return text;
        }

        public string ReadResource(string resourceName)
        {
            var assembly = Assembly.GetExecutingAssembly();

            using var stream = assembly.GetManifestResourceStream(resourceName);
            if (stream == null)
            {
                throw new FileNotFoundException($"Could not find embedded resource '{resourceName}'.");
            }
            using var reader = new StreamReader(stream);
            return reader.ReadToEnd();
        }
    }
}
