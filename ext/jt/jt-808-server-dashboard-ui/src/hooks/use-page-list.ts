import { useMemo, useState } from "react";
import useSWR from "swr";

import { Session } from "@/types";
import { request } from "@/utils/request.ts";

type PageListResponse<T> = {
  total: number;
  data: T[];
};

export const usePageList = <T = Session>(
  path: string,
  pageSize?: number,
  extraParams?: Record<string, string | boolean | undefined>,
) => {
  const [page, setPage] = useState(1);
  const rowsPerPage = pageSize || 10;
  const extraKey = extraParams ? JSON.stringify(extraParams) : "";
  const swrKey = [path, page, rowsPerPage, extraKey] as const;
  const { data, isLoading, isValidating, mutate } = useSWR(
    swrKey,
    async () => {
      const response = await request<PageListResponse<T>>({
        path,
        method: "GET",
        params: {
          pageNumber: page,
          pageSize: rowsPerPage,
          ...extraParams,
        },
      });

      return { ...response, receivedAt: Date.now() };
    },
    {
      keepPreviousData: true,
    },
  );

  const pages = useMemo(() => {
    return data?.total ? Math.ceil(data.total / rowsPerPage) : 0;
  }, [data?.total, rowsPerPage]);

  return {
    page,
    pages,
    tableData: data,
    isLoading,
    isValidating,
    setPage,
    mutate,
  };
};
