package constants.ApiEndpoints;


/** Central location for API endpoint paths used by the framework. */
public final class ApiEndpints {
    private ApiEndpints() {
        throw new IllegalStateException("Utility class");
    }

    public static final String PORTFOLIOS = "/elab/portfolios";
    public static final String PRODUCT = "/elab/v2/projects";
    public static final String PROJECT_BY_ID_V2 = "/elab/v2/projects/{projectId}";
    public static final String FEATURE = "/elab/v2/projects/workstreams";
    public static final String PROJECT_WORKSTREAMS =
            "/elab/projects/workstreams/getAllWorkstreams/{projectId}";
    //delete project
    public static final String DELETE_PROJECT = "/elab/v2/projects/{projectId}";

    // data cleanup
    public static final String PROJECT_LIST = "/elab/projects";
    public static final String PROJECT_RESOURCES = "/elab/projects/{projectId}/resources";
    public static final String PROJECT_REPOSITORIES = "/elab/projects/{projectId}/repositories";
    public static final String PROJECT_DELETE_REPOS = "/elab/projects/repositories/{projectId}/deleteRepos";
    public static final String PIPELINE_DETAILS = "/datapipeline/project/dataflow/v3/details";
    public static final String DATABRICKS_JOB = "/databricks/v1/jobs/{jobId}";
    public static final String DELETE_PORTFOLIO = "/elab/portfolios/{portfolioId}";
}

